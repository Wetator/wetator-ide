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
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.wetator.core.WetatorEngine;
import org.wetator.ide.runner.RunnerMessage.Type;
import org.wetator.ide.runner.StepController.RunStoppedError;
import org.wetator.progresslistener.StdOutProgressListener;

/**
 * The main class of the process that runs the tests.<br>
 * The engine runs in a separate process; so it is always possible to stop a run and the memory needed for the pages is
 * available again after the run. The messages are written to stdout, the commands are read from stdin.
 *
 * @author rbri
 */
public final class WetatorRunner {

  /** The argument to start in step mode. */
  public static final String ARG_STEP = "-step";
  /** The argument for a breakpoint; followed by the position. */
  public static final String ARG_BREAKPOINT = "-breakpoint";
  /** The start of the line with the breakpoints; everything else read from stdin is a {@link RunnerCommand}. */
  static final String BREAKPOINTS = "BREAKPOINTS";
  /** The separator between the breakpoints. */
  static final String SEPARATOR = "\t";

  /**
   * The start point.
   *
   * @param anArgsArray -step (optional), -breakpoint with the position (optional, many), the configuration file and the test files
   */
  public static void main(final String[] anArgsArray) {
    // from now on stdout is reserved for the messages; do this before the logging is initialized
    final PrintStream tmpMessages = new PrintStream(new FileOutputStream(FileDescriptor.out), true,
        StandardCharsets.UTF_8);
    System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
    System.setOut(System.err);

    int tmpPos = 0;
    final boolean tmpStepMode = ARG_STEP.equals(anArgsArray[0]);
    if (tmpStepMode) {
      tmpPos++;
    }

    final List<Breakpoint> tmpBreakpoints = new ArrayList<>();
    while (ARG_BREAKPOINT.equals(anArgsArray[tmpPos])) {
      tmpBreakpoints.add(Breakpoint.decode(anArgsArray[tmpPos + 1]));
      tmpPos += 2;
    }

    final StepController tmpController = new StepController(tmpStepMode);
    tmpController.setBreakpoints(tmpBreakpoints);
    startCommandReader(tmpController);

    final RunnerProgressListener tmpListener = new RunnerProgressListener(aMessage -> {
      synchronized (tmpMessages) {
        tmpMessages.println(aMessage.encode());
      }
    }, tmpController);

    int tmpExitCode = 0;
    final WetatorEngine tmpEngine = new WetatorEngine();
    try {
      tmpEngine.addProgressListener(tmpListener);
      // the same output as from the command line
      tmpEngine.addProgressListener(new ConsoleListener());
      tmpEngine.setConfigFileName(anArgsArray[tmpPos]);
      tmpPos++;
      tmpEngine.init();
      for (int i = tmpPos; i < anArgsArray.length; i++) {
        final File tmpFile = new File(anArgsArray[i]);
        tmpEngine.addTestCase(tmpFile.getName(), tmpFile);
      }
      tmpEngine.executeTests();
    } catch (final Throwable e) {
      e.printStackTrace(); // NOPMD
      tmpMessages.println(new RunnerMessage(Type.ERROR, String.valueOf(e.getMessage())).encode());
      tmpExitCode = 1;
    } finally {
      tmpListener.finished();
      tmpEngine.shutdown();
    }
    // there might be some non daemon threads
    System.exit(tmpExitCode);
  }

  private static void startCommandReader(final StepController aController) {
    final Thread tmpThread = new Thread(() -> {
      try (BufferedReader tmpReader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
        String tmpLine = tmpReader.readLine();
        while (tmpLine != null) {
          handleLine(tmpLine, aController);
          tmpLine = tmpReader.readLine();
        }
      } catch (final IOException e) {
        System.err.println("Lost the connection to the ide: " + e.getMessage()); // NOPMD
      }
      // the ide is gone; don't run forever in the background
      Runtime.getRuntime().halt(2);
    }, "wetator-ide commands");
    tmpThread.setDaemon(true);
    tmpThread.start();
  }

  private static void handleLine(final String aLine, final StepController aController) {
    final String[] tmpParts = aLine.split(SEPARATOR);
    if (!BREAKPOINTS.equals(tmpParts[0])) {
      aController.handle(RunnerCommand.valueOf(aLine));
      return;
    }
    final List<Breakpoint> tmpBreakpoints = new ArrayList<>();
    for (int i = 1; i < tmpParts.length; i++) {
      tmpBreakpoints.add(Breakpoint.decode(tmpParts[i]));
    }
    aController.setBreakpoints(tmpBreakpoints);
  }

  /**
   * Writes the progress to the console of the ide.
   */
  private static final class ConsoleListener extends StdOutProgressListener {

    @Override
    public void error(final Throwable aThrowable) {
      // stopped by the user; this is not a problem
      if (!(aThrowable instanceof RunStoppedError)) {
        super.error(aThrowable);
      }
    }
  }

  /**
   * This class should not be instantiated.
   */
  private WetatorRunner() {
    // nothing
  }
}
