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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.wetator.ide.git.GitChange.Kind;

/**
 * Works with real repositories.
 *
 * @author rbri
 */
public class GitClientTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private File remote;
  private File work;
  private GitClient client;

  @Before
  public void setUp() throws Exception {
    remote = folder.newFolder("remote");
    git(remote, "init", "--bare", "--initial-branch=main");
    work = clone("work");
    client = GitClient.open(work);
  }

  private File clone(final String aName) throws Exception {
    final File tmpDirectory = new File(folder.getRoot(), aName);
    git(folder.getRoot(), "clone", "--quiet", remote.getPath(), aName);
    git(tmpDirectory, "config", "user.name", "Test");
    git(tmpDirectory, "config", "user.email", "test@example.org");
    git(tmpDirectory, "config", "commit.gpgsign", "false");
    git(tmpDirectory, "config", "core.autocrlf", "false");
    git(tmpDirectory, "checkout", "--quiet", "-B", "main");
    return tmpDirectory;
  }

  private static void git(final File aDirectory, final String... anArguments) throws Exception {
    final List<String> tmpCommand = new ArrayList<>(Arrays.asList("git"));
    tmpCommand.addAll(Arrays.asList(anArguments));
    final Process tmpProcess = new ProcessBuilder(tmpCommand).directory(aDirectory).redirectErrorStream(true).start();
    final String tmpOutput = new String(tmpProcess.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    Assert.assertEquals(tmpOutput, 0, tmpProcess.waitFor());
  }

  private void write(final File aDirectory, final String aName, final String aContent) throws IOException {
    final File tmpFile = new File(aDirectory, aName);
    tmpFile.getParentFile().mkdirs();
    Files.write(tmpFile.toPath(), aContent.getBytes(StandardCharsets.UTF_8));
  }

  private String read(final File aDirectory, final String aName) throws IOException {
    return new String(Files.readAllBytes(new File(aDirectory, aName).toPath()), StandardCharsets.UTF_8);
  }

  private String getChanges() throws GitException {
    final StringBuilder tmpResult = new StringBuilder();
    for (final GitChange tmpChange : client.getStatus().getChanges()) {
      tmpResult.append(tmpChange.getKind()).append(' ').append(tmpChange.getPath()).append(';');
    }
    return tmpResult.toString();
  }

  private GitChange find(final String aPath) throws GitException {
    for (final GitChange tmpChange : client.getStatus().getChanges()) {
      if (aPath.equals(tmpChange.getPath())) {
        return tmpChange;
      }
    }
    throw new AssertionError("No change for " + aPath);
  }

  @Test
  public void noRepository() throws Exception {
    Assert.assertNull(GitClient.open(folder.newFolder("plain")));
  }

  @Test
  public void commitPushPull() throws Exception {
    Assert.assertTrue(client.getStatus().isInitial());
    write(work, "a.wett", "open-url || /\n");
    write(work, "dir/größe b.wett", "x\n");
    Assert.assertEquals("UNTRACKED a.wett;UNTRACKED dir/größe b.wett;", getChanges());
    Assert.assertTrue(client.getDiff(find("a.wett"), client.getStatus()).contains("+open-url || /"));

    client.commit(Arrays.asList(find("a.wett")), "first\n\n# no comment ü");
    Assert.assertEquals("UNTRACKED dir/größe b.wett;", getChanges());
    client.push();
    Assert.assertEquals("origin/main", client.getStatus().getUpstream());

    // a second user
    final File tmpOther = clone("other");
    git(tmpOther, "reset", "--quiet", "--hard", "origin/main");
    git(tmpOther, "branch", "--quiet", "--set-upstream-to=origin/main");
    Assert.assertEquals("open-url || /\n", read(tmpOther, "a.wett"));
    write(tmpOther, "a.wett", "open-url || /other\n");
    final GitClient tmpOtherClient = GitClient.open(tmpOther);
    tmpOtherClient.commit(tmpOtherClient.getStatus().getChanges(), "second");
    Assert.assertEquals(1, tmpOtherClient.getStatus().getAhead());
    tmpOtherClient.push();
    Assert.assertEquals(0, tmpOtherClient.getStatus().getAhead());

    // both sides have commits
    client.commit(Arrays.asList(find("dir/größe b.wett")), "third");
    client.pull();
    Assert.assertEquals("open-url || /other\n", read(work, "a.wett"));
    Assert.assertEquals("", getChanges());
    client.push();
  }

  @Test
  public void commitOnlySelected() throws Exception {
    write(work, "a", "1\n2\n3\n4\n");
    write(work, "b", "1\n");
    write(work, "c", "1\n");
    write(work, "d", "1\n");
    client.commit(client.getStatus().getChanges(), "init");

    write(work, "b", "2\n");
    git(work, "add", "b");
    write(work, "c", "2\n");
    Files.delete(new File(work, "d").toPath());
    git(work, "mv", "a", "e");
    Assert.assertEquals("MODIFIED b;MODIFIED c;DELETED d;RENAMED e;", getChanges());
    final String tmpDiff = client.getDiff(find("c"), client.getStatus());
    Assert.assertTrue(tmpDiff, tmpDiff.contains("-1\n+2"));
    Assert.assertTrue(client.getDiff(find("e"), client.getStatus()).contains("rename from a"));

    // b is part of the index but not selected
    client.commit(Arrays.asList(find("c"), find("d"), find("e")), "selected");
    Assert.assertEquals("MODIFIED b;", getChanges());

    // already removed from the index
    git(work, "rm", "--quiet", "c");
    client.commit(Arrays.asList(find("c")), "removed");
    Assert.assertEquals("MODIFIED b;", getChanges());
  }

  @Test
  public void conflict() throws Exception {
    write(work, "a", "1\n");
    client.commit(client.getStatus().getChanges(), "init");
    client.push();
    final File tmpOther = clone("other");
    git(tmpOther, "reset", "--quiet", "--hard", "origin/main");
    git(tmpOther, "branch", "--quiet", "--set-upstream-to=origin/main");
    write(tmpOther, "a", "2\n");
    git(tmpOther, "commit", "--quiet", "-am", "other");
    git(tmpOther, "push", "--quiet");

    write(work, "a", "3\n");
    client.commit(client.getStatus().getChanges(), "mine");
    try {
      client.push();
      Assert.fail("GitException expected");
    } catch (final GitException e) {
      Assert.assertTrue(e.getMessage(), e.getMessage().contains("rejected"));
    }
    try {
      client.pull();
      Assert.fail("GitException expected");
    } catch (final GitException e) {
      Assert.assertTrue(e.getMessage(), e.getMessage().contains("CONFLICT"));
    }
    Assert.assertEquals(Kind.CONFLICT, find("a").getKind());
    Assert.assertTrue(client.isMerging());

    write(work, "a", "4\n");
    client.commit(client.getStatus().getChanges(), "merged");
    Assert.assertFalse(client.isMerging());
    Assert.assertEquals("", getChanges());
    client.push();
  }

  @Test
  public void hookOutput() throws Exception {
    write(work, "a", "1\n");
    write(new File(work, ".git"), "hooks/pre-commit", "#!/bin/sh\necho not today\nexit 1\n");
    new File(work, ".git/hooks/pre-commit").setExecutable(true);
    try {
      client.commit(client.getStatus().getChanges(), "init");
      Assert.fail("GitException expected");
    } catch (final GitException e) {
      Assert.assertTrue(e.getMessage(), e.getMessage().contains("not today"));
    }
  }
}
