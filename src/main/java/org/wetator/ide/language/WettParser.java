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


package org.wetator.ide.language;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.wetator.util.NormalizedString;

/**
 * Parser for the wett format that keeps the positions.<br>
 * The rules are the ones from the {@link org.wetator.scripter.WikiTextScripter}; the scripter itself works only on
 * files and drops the positions.
 *
 * @author rbri
 */
public final class WettParser {

  /** The file extension. */
  public static final String FILE_EXTENSION = ".wett";
  /** The separator between the command and the parameters. */
  public static final String SEPARATOR = "||";
  /** The marker at the end of a line that is continued on the next one. */
  public static final char CONTINUATION = '\\';

  private static final String COMMENT_LINE = "#";
  private static final String COMMENT_LINE2 = "//";

  /**
   * @param aText the content of a wett file; only \n is supported as line separator
   * @return the commands and comments in the order of the file; blank lines are ignored
   */
  public static List<WettCommand> parse(final String aText) {
    final List<WettCommand> tmpResult = new ArrayList<>();

    int tmpLineNo = 0;
    int tmpPos = 0;
    while (tmpPos < aText.length()) {
      final int tmpStart = tmpPos;
      tmpLineNo++;
      final int tmpFirstLine = tmpLineNo;

      int tmpEnd = lineEnd(aText, tmpPos);
      while (isContinued(aText, tmpPos, tmpEnd) && tmpEnd < aText.length()) {
        tmpPos = tmpEnd + 1;
        tmpEnd = lineEnd(aText, tmpPos);
        tmpLineNo++;
      }
      tmpPos = tmpEnd + 1;

      if (!aText.substring(tmpStart, tmpEnd).isBlank()) {
        tmpResult.add(parseCommand(aText, tmpStart, tmpEnd, tmpFirstLine, tmpLineNo));
      }
    }
    return tmpResult;
  }

  /**
   * @param aLine the text of the line
   * @return true if the line ends with a continuation marker
   */
  public static boolean isContinued(final CharSequence aLine) {
    return isContinued(aLine, 0, aLine.length());
  }

  /**
   * @param aLine the text of the line
   * @return true if the line is a comment or a disabled command
   */
  public static boolean isComment(final String aLine) {
    final String tmpLine = aLine.trim();
    return tmpLine.startsWith(COMMENT_LINE) || tmpLine.startsWith(COMMENT_LINE2);
  }

  /**
   * Normalizes the name of a command the same way the engine does.
   *
   * @param aName the name as written
   * @return the normalized name
   */
  public static String normalizeCommandName(final String aName) {
    final String tmpName = aName.trim().replace(' ', '-').replace('_', '-').toLowerCase(Locale.ROOT);
    return new NormalizedString(tmpName).toString();
  }

  private static WettCommand parseCommand(final String aText, final int aStart, final int anEnd, final int aFirstLine,
      final int aLastLine) {
    int tmpStart = aStart;
    while (Character.isWhitespace(aText.charAt(tmpStart))) {
      tmpStart++;
    }

    boolean tmpDisabled = false;
    if (aText.startsWith(COMMENT_LINE, tmpStart)) {
      tmpDisabled = true;
      tmpStart += COMMENT_LINE.length();
    } else if (aText.startsWith(COMMENT_LINE2, tmpStart)) {
      tmpDisabled = true;
      tmpStart += COMMENT_LINE2.length();
    }

    final List<WettParameter> tmpParts = new ArrayList<>();
    int tmpPos = tmpStart;
    while (tmpPos <= anEnd) {
      int tmpSeparator = aText.indexOf(SEPARATOR, tmpPos);
      final boolean tmpLast = tmpSeparator < 0 || tmpSeparator >= anEnd;
      if (tmpLast) {
        tmpSeparator = anEnd;
      }
      // like the scripter: directly adjacent separators are treated as one but a separator at the end starts an empty
      // parameter
      if (tmpLast || tmpSeparator > tmpPos) {
        tmpParts.add(createPart(aText, tmpPos, tmpSeparator));
      }
      tmpPos = tmpSeparator + SEPARATOR.length();
    }
    return new WettCommand(tmpParts.get(0), new ArrayList<>(tmpParts.subList(1, tmpParts.size())), tmpDisabled,
        aFirstLine, aLastLine);
  }

  private static WettParameter createPart(final String aText, final int aStart, final int anEnd) {
    int tmpStart = aStart;
    int tmpEnd = anEnd;
    while (tmpStart < tmpEnd && Character.isWhitespace(aText.charAt(tmpStart))) {
      tmpStart++;
    }
    while (tmpEnd > tmpStart && Character.isWhitespace(aText.charAt(tmpEnd - 1))) {
      tmpEnd--;
    }
    return new WettParameter(aText.substring(tmpStart, tmpEnd), tmpStart, tmpEnd);
  }

  private static int lineEnd(final String aText, final int aFrom) {
    final int tmpEnd = aText.indexOf('\n', aFrom);
    return tmpEnd < 0 ? aText.length() : tmpEnd;
  }

  private static boolean isContinued(final CharSequence aText, final int aStart, final int anEnd) {
    int tmpPos = anEnd - 1;
    while (tmpPos >= aStart && Character.isWhitespace(aText.charAt(tmpPos))) {
      tmpPos--;
    }
    return tmpPos >= aStart && aText.charAt(tmpPos) == CONTINUATION;
  }

  /**
   * This class should not be instantiated.
   */
  private WettParser() {
    // nothing
  }
}
