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


package org.wetator.ide.runner;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Starts and controls the {@link WetatorRunner} process.
 *
 * @author rbri
 */
public final class RunnerProcess {

  private static final Logger LOG = LogManager.getLogger(RunnerProcess.class);
  private static final long STOP_TIMEOUT_IN_SECONDS = 5;

  private final Process process;
  private final Path argumentFile;
  private final IRunnerListener listener;

  /**
   * Starts a new run.
   *
   * @param aConfigFile the wetator configuration
   * @param aFiles the test files
   * @param aStepModeFlag true to wait before every command
   * @param aBreakpoints the breakpoints
   * @param aListener the listener
   * @throws IOException if the process can't be started
   */
  public RunnerProcess(final File aConfigFile, final List<File> aFiles, final boolean aStepModeFlag,
      final Collection<Breakpoint> aBreakpoints, final IRunnerListener aListener) throws IOException {
    listener = aListener;

    final List<String> tmpArguments = new ArrayList<>();
    tmpArguments.add("-Dfile.encoding=UTF-8");
    tmpArguments.add("-cp");
    tmpArguments.add(RunnerClasspath.get());
    tmpArguments.add(WetatorRunner.class.getName());
    if (aStepModeFlag) {
      tmpArguments.add(WetatorRunner.ARG_STEP);
    }
    for (final Breakpoint tmpBreakpoint : aBreakpoints) {
      tmpArguments.add(WetatorRunner.ARG_BREAKPOINT);
      tmpArguments.add(tmpBreakpoint.encode());
    }
    tmpArguments.add(aConfigFile.getAbsolutePath());
    for (final File tmpFile : aFiles) {
      tmpArguments.add(tmpFile.getAbsolutePath());
    }

    // the length of the command line is limited on windows
    argumentFile = Files.createTempFile("wetator-ide", ".args");
    final List<String> tmpLines = new ArrayList<>();
    for (final String tmpArgument : tmpArguments) {
      tmpLines.add(quote(tmpArgument));
    }

    final Process tmpProcess;
    try {
      // the java launcher reads this file using the platform encoding
      Files.write(argumentFile, tmpLines, getNativeCharset());
      final ProcessBuilder tmpBuilder = new ProcessBuilder(getJavaExecutable(), "@" + argumentFile);
      tmpBuilder.directory(aConfigFile.getAbsoluteFile().getParentFile());
      tmpProcess = tmpBuilder.start();
    } catch (final IOException e) {
      deleteArgumentFile();
      throw e;
    }
    process = tmpProcess;

    final Thread tmpOutput = startReader(process.getErrorStream(), StandardCharsets.UTF_8, "output",
        aListener::outputReceived);
    final Thread tmpMessages = startReader(process.getInputStream(), StandardCharsets.UTF_8, "messages",
        this::handleMessage);
    startThread("wait", () -> waitFor(tmpOutput, tmpMessages));
  }

  /**
   * @param aCommand the command to send
   */
  public void send(final RunnerCommand aCommand) {
    sendLine(aCommand.name());
  }

  /**
   * @param aBreakpoints replaces all the current ones
   */
  public void setBreakpoints(final Collection<Breakpoint> aBreakpoints) {
    final StringBuilder tmpLine = new StringBuilder(WetatorRunner.BREAKPOINTS);
    for (final Breakpoint tmpBreakpoint : aBreakpoints) {
      tmpLine.append(WetatorRunner.SEPARATOR).append(tmpBreakpoint.encode());
    }
    sendLine(tmpLine.toString());
  }

  private void sendLine(final String aLine) {
    try {
      final OutputStream tmpOutput = process.getOutputStream();
      synchronized (tmpOutput) {
        tmpOutput.write((aLine + "\n").getBytes(StandardCharsets.UTF_8));
        tmpOutput.flush();
      }
    } catch (final IOException e) {
      // happens if the process has finished in the meantime
      LOG.debug("Can't send '" + aLine + "'.", e);
    }
  }

  /**
   * Stops the run. The runner gets some time to finish the current command and to write the report.
   */
  public void stop() {
    send(RunnerCommand.STOP);
    startThread("stop", () -> {
      try {
        if (!process.waitFor(STOP_TIMEOUT_IN_SECONDS, TimeUnit.SECONDS)) {
          kill();
        }
      } catch (final InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    });
  }

  /**
   * Terminates the process immediately.
   */
  public void kill() {
    process.destroyForcibly();
  }

  /**
   * @return true if the process is still running
   */
  public boolean isAlive() {
    return process.isAlive();
  }

  private void handleMessage(final String aLine) {
    final RunnerMessage tmpMessage = RunnerMessage.decode(aLine);
    if (tmpMessage == null) {
      listener.outputReceived(aLine);
    } else {
      listener.messageReceived(tmpMessage);
    }
  }

  private void waitFor(final Thread... aReaders) {
    int tmpExitCode = -1;
    try {
      tmpExitCode = process.waitFor();
      for (final Thread tmpReader : aReaders) {
        tmpReader.join(TimeUnit.SECONDS.toMillis(STOP_TIMEOUT_IN_SECONDS));
      }
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    } finally {
      deleteArgumentFile();
      listener.terminated(tmpExitCode);
    }
  }

  private void deleteArgumentFile() {
    try {
      Files.deleteIfExists(argumentFile);
    } catch (final IOException e) {
      LOG.debug("Can't delete '" + argumentFile + "'.", e);
    }
  }

  private static Thread startReader(final InputStream anInput, final Charset aCharset, final String aName,
      final Consumer<String> aConsumer) {
    return startThread(aName, () -> {
      try (BufferedReader tmpReader = new BufferedReader(new InputStreamReader(anInput, aCharset))) {
        String tmpLine = tmpReader.readLine();
        while (tmpLine != null) {
          aConsumer.accept(tmpLine);
          tmpLine = tmpReader.readLine();
        }
      } catch (final IOException e) {
        // happens if the process gets killed
        LOG.debug("Reading the output failed.", e);
      }
    });
  }

  private static Thread startThread(final String aName, final Runnable aRunnable) {
    final Thread tmpThread = new Thread(aRunnable, "wetator-ide runner " + aName);
    tmpThread.setDaemon(true);
    tmpThread.start();
    return tmpThread;
  }

  private static String getJavaExecutable() {
    return Path.of(System.getProperty("java.home"), "bin", "java").toString();
  }

  private static Charset getNativeCharset() {
    final String tmpEncoding = System.getProperty("sun.jnu.encoding");
    return tmpEncoding != null && Charset.isSupported(tmpEncoding) ? Charset.forName(tmpEncoding)
        : Charset.defaultCharset();
  }

  /**
   * Quotes a value for the usage inside of an argument file.
   *
   * @param aValue the value
   * @return the quoted value
   */
  static String quote(final String aValue) {
    return '"' + aValue.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
  }
}
