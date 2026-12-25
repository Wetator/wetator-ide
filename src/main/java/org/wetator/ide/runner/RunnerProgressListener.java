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

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.Consumer;

import org.wetator.core.Command;
import org.wetator.core.IProgressListener;
import org.wetator.core.Parameter;
import org.wetator.core.TestCase;
import org.wetator.core.WetatorContext;
import org.wetator.core.WetatorEngine;
import org.wetator.exception.AssertionException;
import org.wetator.ide.runner.RunnerMessage.Type;
import org.wetator.ide.runner.StepController.RunStoppedError;

/**
 * Sends the progress of the engine to the ide and waits between the commands if needed.
 *
 * @author rbri
 */
public final class RunnerProgressListener implements IProgressListener {

  private final Consumer<RunnerMessage> target;
  private final StepController stepController;

  private WetatorEngine engine;
  private boolean comment;
  private boolean ignored;
  private boolean pageReported;

  /**
   * The constructor.
   *
   * @param aTarget the receiver of the messages
   * @param aStepController the controller
   */
  public RunnerProgressListener(final Consumer<RunnerMessage> aTarget, final StepController aStepController) {
    target = aTarget;
    stepController = aStepController;
  }

  @Override
  public void init(final WetatorEngine aWetatorEngine) {
    engine = aWetatorEngine;
  }

  @Override
  public void start(final WetatorEngine aWetatorEngine) {
    engine = aWetatorEngine;
    send(Type.RUN_START, getOutputDir().getAbsolutePath());
  }

  @Override
  public void testCaseStart(final TestCase aTestCase) {
    send(Type.CASE_START, aTestCase.getName(), aTestCase.getFile().getAbsolutePath());
  }

  @Override
  public void testRunStart(final String aBrowserName) {
    send(Type.BROWSER_START, aBrowserName);
  }

  @Override
  public void testFileStart(final String aFileName) {
    send(Type.FILE_START, aFileName);
  }

  @Override
  public void executeCommandStart(final WetatorContext aContext, final Command aCommand) {
    comment = aCommand.isComment();
    ignored = false;
    pageReported = false;
    send(Type.COMMAND_START, aContext.getFile().getAbsolutePath(), Integer.toString(aCommand.getLineNo()),
        toText(aContext, aCommand), Boolean.toString(comment));

    if (!comment) {
      stepController.commandReached(new Breakpoint(aContext.getFile(), aCommand.getLineNo()));
      final boolean tmpWait = stepController.isWaitRequired();
      if (tmpWait) {
        send(Type.PAUSED);
      }
      stepController.await();
      if (tmpWait) {
        send(Type.RESUMED);
      }
    }
  }

  @Override
  public void executeCommandSuccess() {
    send(Type.COMMAND_SUCCESS);
  }

  @Override
  public void executeCommandIgnored() {
    ignored = true;
    send(Type.COMMAND_IGNORED);
  }

  @Override
  public void executeCommandFailure(final AssertionException anAssertionException) {
    send(Type.COMMAND_FAILURE, getMessage(anAssertionException));
  }

  @Override
  public void executeCommandError(final Throwable aThrowable) {
    send(Type.COMMAND_ERROR, getMessage(aThrowable));
  }

  @Override
  public void executeCommandEnd() {
    // most of the assertions do not save the page; but the page might have changed in the meantime
    if (stepController.isStepMode() && !comment && !ignored && !pageReported) {
      engine.getBrowser().saveCurrentWindowToLog();
    }
    // the end of a module is reported after the end of the last command inside
    comment = false;
    send(Type.COMMAND_END);
  }

  @Override
  public void testFileEnd() {
    send(Type.FILE_END);
  }

  @Override
  public void testRunIgnored() {
    send(Type.BROWSER_IGNORED);
  }

  @Override
  public void testRunEnd() {
    send(Type.BROWSER_END);
  }

  @Override
  public void testCaseEnd() {
    send(Type.CASE_END);
  }

  @Override
  public void end(final WetatorEngine aWetatorEngine) {
    // the report is written by one of the next listeners, see WetatorRunner
  }

  /**
   * Has to be called after all the listeners are done.
   */
  public void finished() {
    String tmpReport = "";
    if (engine != null && engine.getConfiguration() != null) {
      for (final String tmpTemplate : engine.getConfiguration().getXslTemplates()) {
        final File tmpFile = new File(getOutputDir(), new File(tmpTemplate).getName() + ".html");
        if (tmpReport.isEmpty() && tmpFile.isFile()) {
          tmpReport = tmpFile.getAbsolutePath();
        }
      }
      if (engine.getConfiguration().getXslTemplates().isEmpty()) {
        tmpReport = writeDefaultReport();
      }
    }
    if (!tmpReport.isEmpty()) {
      System.err.println("Report:     '" + tmpReport + "'"); // NOPMD
    }
    send(Type.RUN_END, tmpReport);
  }

  private String writeDefaultReport() {
    try {
      final File tmpReport = ReportWriter.write(engine.getConfiguration());
      return tmpReport == null ? "" : tmpReport.getAbsolutePath();
    } catch (final IOException e) {
      // the results are still valid; this is visible in the console
      System.err.println("Can't write the report: " + e); // NOPMD
      return "";
    }
  }

  @Override
  public void htmlDescribe(final String aHtmlDescription) {
    // part of the report only
  }

  @Override
  public void responseStored(final String aResponseFileName) {
    reportPage(aResponseFileName, false);
  }

  @Override
  public void highlightedResponse(final String aResponseFileName) {
    // the engine marks the control before using it
    reportPage(aResponseFileName, true);
  }

  private void reportPage(final String aResponseFileName, final boolean aBeforeFlag) {
    pageReported = true;
    final int tmpQuery = aResponseFileName.indexOf('?');
    final String tmpFileName = tmpQuery < 0 ? aResponseFileName : aResponseFileName.substring(0, tmpQuery);
    send(Type.PAGE, new File(getOutputDir(), tmpFileName).getAbsolutePath(),
        tmpQuery < 0 ? "" : aResponseFileName.substring(tmpQuery + 1), Boolean.toString(aBeforeFlag));
  }

  @Override
  public void error(final Throwable aThrowable) {
    if (!(aThrowable instanceof RunStoppedError)) {
      send(Type.ERROR, getMessage(aThrowable));
    }
  }

  @Override
  public void warn(final String aMessageKey, final Object[] aParameters, final String aDetails) {
    // part of the report only
  }

  @Override
  public void info(final String aMessageKey, final Object... aParameters) {
    // part of the report only
  }

  /**
   * The same notation as used in the wett file but with the values of the variables. The secrets are still hidden.
   */
  private static String toText(final WetatorContext aContext, final Command aCommand) {
    final StringBuilder tmpResult = new StringBuilder(aCommand.isComment() ? "# " : "").append(aCommand.getName());
    String tmpDelimiter = aCommand.getName().isEmpty() ? "" : "  ||  ";
    for (final Parameter tmpParameter : Arrays.asList(aCommand.getFirstParameter(), aCommand.getSecondParameter(),
        aCommand.getThirdParameter())) {
      if (tmpParameter == null) {
        break;
      }
      // nobody needs the variables inside of comments
      final String tmpValue = aCommand.isComment() ? tmpParameter.getValue()
          : tmpParameter.getValue(aContext).toString();
      tmpResult.append(tmpDelimiter).append(tmpValue.replaceAll("\\s+", " "));
      tmpDelimiter = "  ||  ";
    }
    return tmpResult.toString();
  }

  private File getOutputDir() {
    return engine.getConfiguration().getOutputDir();
  }

  private static String getMessage(final Throwable aThrowable) {
    return aThrowable.getMessage() == null ? aThrowable.toString() : aThrowable.getMessage();
  }

  private void send(final Type aType, final String... aValues) {
    target.accept(new RunnerMessage(aType, aValues));
  }
}
