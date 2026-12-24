/*
 * Copyright (c) 2008-2026 wetator.org
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package org.wetator.ide.git;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.wetator.ide.git.GitChange.Kind;

/**
 * Minimal git support based on the installed git command.<br>
 * This way all the settings, credential helpers and ssh keys already in use are working here also. All methods are
 * blocking.
 *
 * @author rbri
 */
public final class GitClient {

  private static final long LOCAL_TIMEOUT_IN_SECONDS = 60;
  private static final long REMOTE_TIMEOUT_IN_SECONDS = 300;

  private final File root;

  private GitClient(final File aRoot) {
    root = aRoot;
  }

  /**
   * @param aDirectory any directory
   * @return the client for the repository the directory is part of or null if this is no repository
   * @throws GitException if git is not available
   */
  public static GitClient open(final File aDirectory) throws GitException {
    final Result tmpResult = execute(aDirectory, LOCAL_TIMEOUT_IN_SECONDS, null, "rev-parse", "--show-toplevel");
    if (tmpResult.exitCode != 0) {
      return null;
    }
    return new GitClient(new File(tmpResult.output.trim()));
  }

  /**
   * @return the root directory of the working tree
   */
  public File getRoot() {
    return root;
  }

  /**
   * @return the status
   * @throws GitException in case of problems
   */
  public GitStatus getStatus() throws GitException {
    return GitStatus
        .parse(run(LOCAL_TIMEOUT_IN_SECONDS, null, "status", "--porcelain=v2", "--branch", "--untracked-files=all", "-z"));
  }

  /**
   * @param aChange the change
   * @param aStatus the status the change is part of
   * @return the difference between the last commit and the working tree
   * @throws GitException in case of problems
   */
  public String getDiff(final GitChange aChange, final GitStatus aStatus) throws GitException {
    if (aChange.getKind() == Kind.UNTRACKED || aStatus.isInitial()) {
      // exit code 1 signals only that there are differences
      final Result tmpResult = execute(root, LOCAL_TIMEOUT_IN_SECONDS, null, "diff", "--no-color", "--no-ext-diff",
          "--no-index", "--", "/dev/null", aChange.getPath());
      if (tmpResult.exitCode > 1) {
        throw new GitException(tmpResult.getMessage());
      }
      return tmpResult.output;
    }

    final List<String> tmpArguments = new ArrayList<>(
        Arrays.asList("diff", "--no-color", "--no-ext-diff", "--find-renames", "HEAD", "--"));
    addPaths(tmpArguments, Arrays.asList(aChange));
    return run(LOCAL_TIMEOUT_IN_SECONDS, null, tmpArguments.toArray(new String[0]));
  }

  /**
   * Commits only the given changes.
   *
   * @param aChanges the changes
   * @param aMessage the commit message
   * @return the output of git
   * @throws GitException in case of problems
   */
  public String commit(final List<GitChange> aChanges, final String aMessage) throws GitException {
    final List<String> tmpAdd = new ArrayList<>(Arrays.asList("add", "--all", "--"));
    final int tmpNoOfOptions = tmpAdd.size();
    for (final GitChange tmpChange : aChanges) {
      // git complains about files missing in the working tree and in the index
      if (tmpChange.getKind() != Kind.DELETED || !tmpChange.isRemovalStaged()) {
        tmpAdd.add(tmpChange.getPath());
      }
      if (tmpChange.getOriginalPath() != null && !tmpChange.isRemovalStaged()) {
        tmpAdd.add(tmpChange.getOriginalPath());
      }
    }
    if (tmpAdd.size() > tmpNoOfOptions) {
      run(LOCAL_TIMEOUT_IN_SECONDS, null, tmpAdd.toArray(new String[0]));
    }

    final List<String> tmpCommit = new ArrayList<>(Arrays.asList("commit", "--file=-"));
    if (!isMerging()) {
      // ignore everything else that is already part of the index; git does not support this for a merge
      tmpCommit.addAll(Arrays.asList("--only", "--"));
      addPaths(tmpCommit, aChanges);
    }
    return run(LOCAL_TIMEOUT_IN_SECONDS, aMessage, tmpCommit.toArray(new String[0]));
  }

  /**
   * @return true if a merge has to be finished by a commit
   * @throws GitException in case of problems
   */
  public boolean isMerging() throws GitException {
    return execute(root, LOCAL_TIMEOUT_IN_SECONDS, null, "rev-parse", "--quiet", "--verify",
        "MERGE_HEAD").exitCode == 0;
  }

  /**
   * Pushes the current branch. If there is no upstream so far the branch is created at the remote.
   *
   * @return the output of git
   * @throws GitException in case of problems
   */
  public String push() throws GitException {
    final GitStatus tmpStatus = getStatus();
    if (tmpStatus.getBranch() == null) {
      throw new GitException("There is no branch checked out.");
    }
    if (tmpStatus.getUpstream() != null) {
      return run(REMOTE_TIMEOUT_IN_SECONDS, null, "push");
    }

    final List<String> tmpRemotes = Arrays.asList(run(LOCAL_TIMEOUT_IN_SECONDS, null, "remote").trim().split("\\s+"));
    if (tmpRemotes.get(0).isEmpty()) {
      throw new GitException("The repository has no remote.");
    }
    final String tmpRemote = tmpRemotes.contains("origin") ? "origin" : tmpRemotes.get(0);
    return run(REMOTE_TIMEOUT_IN_SECONDS, null, "push", "--set-upstream", tmpRemote, tmpStatus.getBranch());
  }

  /**
   * Pulls the current branch. The configured strategy is used; the default is a merge.
   *
   * @return the output of git
   * @throws GitException in case of problems; e.g. if there are conflicts
   */
  public String pull() throws GitException {
    final GitStatus tmpStatus = getStatus();
    if (tmpStatus.getUpstream() == null) {
      throw new GitException("The current branch has no upstream branch. Push the branch first.");
    }
    if (isConfigured("pull.rebase") || isConfigured("pull.ff")
        || isConfigured("branch." + tmpStatus.getBranch() + ".rebase")) {
      return run(REMOTE_TIMEOUT_IN_SECONDS, null, "pull", "--no-edit");
    }
    return run(REMOTE_TIMEOUT_IN_SECONDS, null, "pull", "--no-edit", "--no-rebase");
  }

  private boolean isConfigured(final String aKey) throws GitException {
    return execute(root, LOCAL_TIMEOUT_IN_SECONDS, null, "config", "--get", aKey).exitCode == 0;
  }

  private static void addPaths(final List<String> anArguments, final List<GitChange> aChanges) {
    for (final GitChange tmpChange : aChanges) {
      anArguments.add(tmpChange.getPath());
      if (tmpChange.getOriginalPath() != null) {
        anArguments.add(tmpChange.getOriginalPath());
      }
    }
  }

  private String run(final long aTimeoutInSeconds, final String anInput, final String... anArguments)
      throws GitException {
    final Result tmpResult = execute(root, aTimeoutInSeconds, anInput, anArguments);
    if (tmpResult.exitCode != 0) {
      throw new GitException(tmpResult.getMessage());
    }
    // git writes the progress to stderr
    return tmpResult.output.isEmpty() ? tmpResult.error : tmpResult.output;
  }

  private static Result execute(final File aDirectory, final long aTimeoutInSeconds, final String anInput,
      final String... anArguments) throws GitException {
    // take the names of the files as they are
    final List<String> tmpCommand = new ArrayList<>(Arrays.asList("git", "--literal-pathspecs", "--no-pager"));
    tmpCommand.addAll(Arrays.asList(anArguments));
    final ProcessBuilder tmpBuilder = new ProcessBuilder(tmpCommand);
    tmpBuilder.directory(aDirectory);
    // there is no terminal to ask for a password; the credential helpers are still able to open a window
    tmpBuilder.environment().put("GIT_TERMINAL_PROMPT", "0");
    // the status is only for information; don't block other git clients
    tmpBuilder.environment().put("GIT_OPTIONAL_LOCKS", "0");

    final Process tmpProcess;
    try {
      tmpProcess = tmpBuilder.start();
    } catch (final IOException e) {
      throw new GitException("Can't start git. Is git installed and part of the PATH? (" + e.getMessage() + ")", e);
    }

    final StreamReader tmpOutput = new StreamReader(tmpProcess.getInputStream());
    final StreamReader tmpError = new StreamReader(tmpProcess.getErrorStream());
    try {
      try (OutputStream tmpInput = tmpProcess.getOutputStream()) {
        if (anInput != null) {
          tmpInput.write(anInput.getBytes(StandardCharsets.UTF_8));
        }
      } catch (final IOException e) {
        // git finished without reading the input; the exit code tells the reason
        tmpError.append(e.getMessage());
      }
      if (!tmpProcess.waitFor(aTimeoutInSeconds, TimeUnit.SECONDS)) {
        throw new GitException("'git " + anArguments[0] + "' did not finish within " + aTimeoutInSeconds + " seconds.");
      }
      return new Result(tmpProcess.exitValue(), tmpOutput.getText(), tmpError.getText());
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new GitException("'git " + anArguments[0] + "' was interrupted.", e);
    } finally {
      tmpProcess.destroyForcibly();
    }
  }

  /**
   * The result of a git command.
   */
  private static final class Result {
    private final int exitCode;
    private final String output;
    private final String error;

    private Result(final int anExitCode, final String anOutput, final String anError) {
      exitCode = anExitCode;
      output = anOutput;
      error = anError;
    }

    private String getMessage() {
      final String tmpMessage = (error.trim() + "\n" + output.trim()).trim();
      return tmpMessage.isEmpty() ? "Git failed with exit code " + exitCode + "." : tmpMessage;
    }
  }

  /**
   * Reads a stream in the background, otherwise git blocks if the buffer is full.
   */
  private static final class StreamReader {
    private static final long JOIN_TIMEOUT_IN_MILLIS = 5000;

    private final ByteArrayOutputStream content = new ByteArrayOutputStream();
    private final Thread thread;

    private StreamReader(final InputStream anInput) {
      thread = new Thread(() -> {
        try (InputStream tmpInput = anInput) {
          tmpInput.transferTo(content);
        } catch (final IOException e) {
          append(e.getMessage());
        }
      }, "wetator-ide git");
      thread.setDaemon(true);
      thread.start();
    }

    private void append(final String aText) {
      content.writeBytes(String.valueOf(aText).getBytes(StandardCharsets.UTF_8));
    }

    private String getText() throws InterruptedException {
      // a process started by git (e.g. the credential cache) might keep the stream open
      thread.join(JOIN_TIMEOUT_IN_MILLIS);
      return content.toString(StandardCharsets.UTF_8);
    }
  }
}
