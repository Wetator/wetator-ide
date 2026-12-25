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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.wetator.ide.browser.PageLocation;

/**
 * The results of a run, build from the messages of the runner.
 *
 * @author rbri
 */
public final class RunModel {

  /**
   * The status of an entry; sorted by importance.
   */
  public enum Status {
    /** No result available or needed. */
    NONE(""),
    /** Successful. */
    OK("ok"),
    /** Not executed because of a previous error. */
    IGNORED("ignored"),
    /** Execution is in progress. */
    RUNNING("running"),
    /** Waiting in step mode. */
    WAITING("next"),
    /** An assertion failed. */
    FAILED("failed"),
    /** The command was not executed successfully. */
    ERROR("error");

    private final String label;

    Status(final String aLabel) {
      label = aLabel;
    }

    /**
     * @return the text shown to the user
     */
    public String getLabel() {
      return label;
    }
  }

  private final List<Entry> entries = new ArrayList<>();
  private final Deque<Entry> commandStack = new ArrayDeque<>();
  private final Map<String, Entry> worstEntries = new HashMap<>();
  private Entry testCase;
  private Entry browser;
  private PageLocation lastPage;
  private String reportFile = "";
  private int steps;
  private int failures;
  private int errors;
  private int ignored;

  /**
   * Processes the message.
   *
   * @param aMessage the message
   * @return the entry that was added or changed or null
   */
  public Entry handle(final RunnerMessage aMessage) {
    switch (aMessage.getType()) {
      case CASE_START:
        commandStack.clear();
        testCase = add(new Entry(0, true, aMessage.getValue(1), 0, aMessage.getValue(0)));
        testCase.status = Status.RUNNING;
        return testCase;
      case CASE_END:
        return finish(testCase);
      case BROWSER_START:
        commandStack.clear();
        lastPage = null;
        browser = add(new Entry(1, true, testCase == null ? "" : testCase.file, 0, aMessage.getValue(0)));
        browser.status = Status.RUNNING;
        return browser;
      case BROWSER_IGNORED:
        return setStatus(browser, Status.IGNORED);
      case BROWSER_END:
        commandStack.clear();
        return finish(browser);
      case COMMAND_START:
        return startCommand(aMessage);
      case PAUSED:
        return setStatus(commandStack.peek(), Status.WAITING);
      case RESUMED:
        return setStatus(commandStack.peek(), Status.RUNNING);
      case COMMAND_SUCCESS:
        return setResult(Status.OK, "");
      case COMMAND_IGNORED:
        ignored++;
        return setResult(Status.IGNORED, "");
      case COMMAND_FAILURE:
        failures++;
        return setResult(Status.FAILED, aMessage.getValue(0));
      case COMMAND_ERROR:
        errors++;
        return setResult(Status.ERROR, aMessage.getValue(0));
      case COMMAND_END:
        return endCommand();
      case PAGE:
        lastPage = new PageLocation(new File(aMessage.getValue(0)), aMessage.getValue(1));
        final Entry tmpCommand = commandStack.peek();
        if (tmpCommand != null) {
          tmpCommand.page = lastPage;
          if (Boolean.parseBoolean(aMessage.getValue(2))) {
            tmpCommand.pageBefore = lastPage;
            tmpCommand.controlHighlighted = true;
          }
        }
        return tmpCommand;
      case ERROR:
        return addError(aMessage.getValue(0));
      case RUN_END:
        reportFile = aMessage.getValue(0);
        return null;
      default:
        return null;
    }
  }

  /**
   * Has to be called if the process is gone.
   */
  public void terminated() {
    for (final Entry tmpEntry : entries) {
      if (tmpEntry.status == Status.RUNNING || tmpEntry.status == Status.WAITING) {
        tmpEntry.status = tmpEntry.isGroup() ? Status.IGNORED : Status.NONE;
      }
    }
    commandStack.clear();
  }

  private Entry startCommand(final RunnerMessage aMessage) {
    final boolean tmpComment = Boolean.parseBoolean(aMessage.getValue(3));
    final Entry tmpEntry = add(new Entry(2 + commandStack.size(), false, aMessage.getValue(0),
        Integer.parseInt(aMessage.getValue(1)), aMessage.getValue(2)));
    tmpEntry.pageBefore = lastPage;
    if (!tmpComment) {
      steps++;
      tmpEntry.status = Status.RUNNING;
    }
    commandStack.push(tmpEntry);
    return tmpEntry;
  }

  private Entry endCommand() {
    final Entry tmpEntry = commandStack.poll();
    if (tmpEntry != null && tmpEntry.page == null) {
      tmpEntry.page = lastPage;
    }
    return tmpEntry;
  }

  private Entry setResult(final Status aStatus, final String aMessage) {
    final Entry tmpEntry = setStatus(commandStack.peek(), aStatus);
    if (tmpEntry != null) {
      tmpEntry.message = aMessage;
      worstEntries.merge(key(tmpEntry.file, tmpEntry.line), tmpEntry,
          (anOld, aNew) -> aNew.status.compareTo(anOld.status) >= 0 ? aNew : anOld);
      raise(browser, aStatus);
      raise(testCase, aStatus);
    }
    return tmpEntry;
  }

  private Entry addError(final String aMessage) {
    errors++;
    final Entry tmpEntry = add(new Entry(testCase == null ? 0 : 2, false, testCase == null ? "" : testCase.file, 0, ""));
    tmpEntry.status = Status.ERROR;
    tmpEntry.message = aMessage;
    raise(browser, Status.ERROR);
    raise(testCase, Status.ERROR);
    return tmpEntry;
  }

  private Entry add(final Entry anEntry) {
    entries.add(anEntry);
    return anEntry;
  }

  private static Entry setStatus(final Entry anEntry, final Status aStatus) {
    if (anEntry != null) {
      anEntry.status = aStatus;
    }
    return anEntry;
  }

  private static void raise(final Entry anEntry, final Status aStatus) {
    if (anEntry != null && aStatus.compareTo(Status.FAILED) >= 0 && aStatus.compareTo(anEntry.status) > 0) {
      anEntry.status = aStatus;
    }
  }

  private static Entry finish(final Entry anEntry) {
    return anEntry != null && anEntry.status == Status.RUNNING ? setStatus(anEntry, Status.OK) : anEntry;
  }

  private static String key(final String aFile, final int aLine) {
    return aLine + "|" + aFile;
  }

  /**
   * @return the entries
   */
  public List<Entry> getEntries() {
    return Collections.unmodifiableList(entries);
  }

  /**
   * @param aFile the test file
   * @return for every executed line the entry with the worst result
   */
  public List<Entry> getWorstEntries(final File aFile) {
    final List<Entry> tmpResult = new ArrayList<>();
    for (final Entry tmpEntry : worstEntries.values()) {
      if (new File(tmpEntry.file).equals(aFile)) {
        tmpResult.add(tmpEntry);
      }
    }
    return tmpResult;
  }

  /**
   * @param aFile the test file
   * @param aLine the line (starting with 1)
   * @return the entry with the worst result for this line or null if the line was not executed
   */
  public Entry getWorstEntry(final File aFile, final int aLine) {
    for (final Entry tmpEntry : getWorstEntries(aFile)) {
      if (tmpEntry.line == aLine) {
        return tmpEntry;
      }
    }
    return null;
  }

  /**
   * @param anEntry the entry
   * @return true if there is no worse result for the same line
   */
  public boolean isWorst(final Entry anEntry) {
    return worstEntries.get(key(anEntry.file, anEntry.line)) == anEntry;
  }

  /**
   * @return the html report or null if there is none
   */
  public File getReportFile() {
    return reportFile.isEmpty() ? null : new File(reportFile);
  }

  /**
   * @return true if there was no failure and no error
   */
  public boolean isSuccessful() {
    return failures + errors == 0;
  }

  /**
   * @return the summary
   */
  public String getSummary() {
    return "Steps: " + steps + ",  Errors: " + errors + ",  Failures: " + failures + ",  Ignored: " + ignored;
  }

  /**
   * One line of the results.
   */
  public static final class Entry {
    private final int depth;
    private final boolean group;
    private final String file;
    private final int line;
    private final String text;
    private Status status = Status.NONE;
    private String message = "";
    private PageLocation page;
    private PageLocation pageBefore;
    private boolean controlHighlighted;

    private Entry(final int aDepth, final boolean aGroupFlag, final String aFile, final int aLine,
        final String aText) {
      depth = aDepth;
      group = aGroupFlag;
      file = Objects.requireNonNull(aFile);
      line = aLine;
      text = aText;
    }

    /**
     * @return the level for the indentation
     */
    public int getDepth() {
      return depth;
    }

    /**
     * @return true for test cases and browsers
     */
    public boolean isGroup() {
      return group;
    }

    /**
     * @return the test file or null
     */
    public File getFile() {
      return file.isEmpty() ? null : new File(file);
    }

    /**
     * @return the line (starting with 1) or 0
     */
    public int getLine() {
      return line;
    }

    /**
     * @return the command
     */
    public String getText() {
      return text;
    }

    /**
     * @return the status
     */
    public Status getStatus() {
      return status;
    }

    /**
     * @return the message for a failure or an error
     */
    public String getMessage() {
      return message;
    }

    /**
     * @return the page as seen before the command (with the used control highlighted if available) or null
     */
    public PageLocation getPageBefore() {
      return pageBefore;
    }

    /**
     * @return true if the command has changed a page using one of the controls; the page before the command shows this
     *         control
     */
    public boolean hasUsedControl() {
      return controlHighlighted && page != null && !page.getFile().equals(pageBefore.getFile());
    }

    /**
     * @return the page as seen after the command or null
     */
    public PageLocation getPage() {
      return page;
    }
  }
}
