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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A message from the runner process to the ide. A message is transfered as one line, the values are separated by tabs.
 *
 * @author rbri
 */
public final class RunnerMessage {

  /**
   * The different types of messages.
   */
  public enum Type {
    /** The run was started; values: output directory. */
    RUN_START,
    /** The run is finished; values: report file or empty. */
    RUN_END,
    /** A test case starts; values: name, file. */
    CASE_START,
    /** A test case is finished. */
    CASE_END,
    /** The run for one browser starts; values: browser. */
    BROWSER_START,
    /** The run for one browser was ignored. */
    BROWSER_IGNORED,
    /** The run for one browser is finished. */
    BROWSER_END,
    /** A test file or a module starts; values: file. */
    FILE_START,
    /** A test file or a module is finished. */
    FILE_END,
    /** A command starts; values: file, line, command, true if this is a comment. */
    COMMAND_START,
    /** The runner waits before executing the last started command. */
    PAUSED,
    /** The runner continues. */
    RESUMED,
    /** The command was successful. */
    COMMAND_SUCCESS,
    /** The command was ignored. */
    COMMAND_IGNORED,
    /** An assertion failed; values: message. */
    COMMAND_FAILURE,
    /** The command failed; values: message. */
    COMMAND_ERROR,
    /** The command is finished. */
    COMMAND_END,
    /** The page as seen by the browser was saved; values: file, query of the url, true if before the action. */
    PAGE,
    /** A problem outside of a command; values: message. */
    ERROR
  }

  private static final char SEPARATOR = '\t';

  private final Type type;
  private final List<String> values;

  /**
   * The constructor.
   *
   * @param aType the type
   * @param aValues the values; null is replaced by the empty string
   */
  public RunnerMessage(final Type aType, final String... aValues) {
    this(aType, Arrays.asList(aValues));
  }

  private RunnerMessage(final Type aType, final List<String> aValues) {
    type = aType;
    values = new ArrayList<>(aValues);
    values.replaceAll(aValue -> aValue == null ? "" : aValue);
  }

  /**
   * @return the type
   */
  public Type getType() {
    return type;
  }

  /**
   * @param anIndex the index (starting with 0)
   * @return the value or the empty string if there is no such value
   */
  public String getValue(final int anIndex) {
    return anIndex < values.size() ? values.get(anIndex) : "";
  }

  /**
   * @return the single line representing this message
   */
  public String encode() {
    final StringBuilder tmpResult = new StringBuilder(type.name());
    for (final String tmpValue : values) {
      tmpResult.append(SEPARATOR);
      for (int i = 0; i < tmpValue.length(); i++) {
        final char tmpChar = tmpValue.charAt(i);
        switch (tmpChar) {
          case '\\':
            tmpResult.append("\\\\");
            break;
          case '\t':
            tmpResult.append("\\t");
            break;
          case '\n':
            tmpResult.append("\\n");
            break;
          case '\r':
            tmpResult.append("\\r");
            break;
          default:
            tmpResult.append(tmpChar);
            break;
        }
      }
    }
    return tmpResult.toString();
  }

  /**
   * @param aLine the line created by {@link #encode()}
   * @return the message or null if this is no valid message
   */
  public static RunnerMessage decode(final String aLine) {
    final String[] tmpParts = aLine.split(String.valueOf(SEPARATOR), -1);
    final Type tmpType;
    try {
      tmpType = Type.valueOf(tmpParts[0]);
    } catch (final IllegalArgumentException e) {
      return null;
    }

    final List<String> tmpValues = new ArrayList<>();
    for (int i = 1; i < tmpParts.length; i++) {
      tmpValues.add(unescape(tmpParts[i]));
    }
    return new RunnerMessage(tmpType, tmpValues);
  }

  private static String unescape(final String aValue) {
    final StringBuilder tmpResult = new StringBuilder(aValue.length());
    boolean tmpEscaped = false;
    for (int i = 0; i < aValue.length(); i++) {
      final char tmpChar = aValue.charAt(i);
      if (tmpEscaped) {
        tmpEscaped = false;
        switch (tmpChar) {
          case 't':
            tmpResult.append('\t');
            break;
          case 'n':
            tmpResult.append('\n');
            break;
          case 'r':
            tmpResult.append('\r');
            break;
          default:
            tmpResult.append(tmpChar);
            break;
        }
      } else if (tmpChar == '\\') {
        tmpEscaped = true;
      } else {
        tmpResult.append(tmpChar);
      }
    }
    return tmpResult.toString();
  }
}
