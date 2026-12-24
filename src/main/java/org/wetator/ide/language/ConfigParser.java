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

/**
 * Parser for the configuration files that keeps the positions.<br>
 * The rules are the ones from {@link java.util.Properties#load(java.io.InputStream)}.
 *
 * @author rbri
 */
public final class ConfigParser {

  private static final int UNICODE_LENGTH = 4;

  /**
   * @param aText the content of the file; only \n is supported as line separator
   * @return the properties in the order of the file
   */
  public static List<ConfigEntry> parse(final String aText) {
    final List<ConfigEntry> tmpResult = new ArrayList<>();
    int tmpLineNo = 0;
    int tmpPos = 0;
    while (tmpPos < aText.length()) {
      tmpLineNo++;
      final int tmpFirstLine = tmpLineNo;
      final int tmpStart = skipBlanks(aText, tmpPos, lineEnd(aText, tmpPos));
      int tmpEnd = lineEnd(aText, tmpPos);

      // a line with nothing else than the continuation marker is the same as a blank line
      final boolean tmpBlank = tmpStart == tmpEnd || tmpStart + 1 == tmpEnd && aText.charAt(tmpStart) == '\\';
      if (!tmpBlank && !isComment(aText, tmpStart)) {
        while (tmpEnd < aText.length() && isContinued(aText, tmpStart, tmpEnd)) {
          tmpEnd = lineEnd(aText, tmpEnd + 1);
          tmpLineNo++;
        }
        tmpResult.add(parseEntry(aText, tmpStart, tmpEnd, tmpFirstLine));
      }
      tmpPos = tmpEnd + 1;
    }
    return tmpResult;
  }

  /**
   * @param aLine the text of the line
   * @return true if this is a comment
   */
  public static boolean isComment(final String aLine) {
    final int tmpStart = skipBlanks(aLine, 0, aLine.length());
    return tmpStart < aLine.length() && isComment(aLine, tmpStart);
  }

  /**
   * @param aLine the text of the line
   * @return true if the property continues on the next line
   */
  public static boolean isContinued(final String aLine) {
    return isContinued(aLine, 0, aLine.length());
  }

  /**
   * @param aText the text of a property
   * @return the offset of the end of the key
   */
  public static int findKeyEnd(final String aText) {
    return findKeyEnd(aText, skipBlanks(aText, 0, aText.length()), aText.length());
  }

  /**
   * @param aText the text of a property
   * @return the offset of the start of the value or -1 if there is no separator so far
   */
  public static int findValueStart(final String aText) {
    final int tmpKeyEnd = findKeyEnd(aText);
    return tmpKeyEnd >= aText.length() ? -1 : findValueStart(aText, tmpKeyEnd, aText.length());
  }

  private static ConfigEntry parseEntry(final String aText, final int aStart, final int anEnd, final int aLine) {
    final int tmpKeyEnd = findKeyEnd(aText, aStart, anEnd);
    final int tmpValueStart = findValueStart(aText, tmpKeyEnd, anEnd);

    final Unescaper tmpKey = new Unescaper(aText.substring(aStart, tmpKeyEnd));
    final Unescaper tmpValue = new Unescaper(aText.substring(tmpValueStart, anEnd));
    return new ConfigEntry(tmpKey.result.toString(), tmpValue.result.toString(), aLine,
        new int[] { aStart, tmpKeyEnd, tmpValueStart, anEnd },
        tmpKey.invalidEscape == null ? tmpValue.invalidEscape : tmpKey.invalidEscape);
  }

  private static int findKeyEnd(final String aText, final int aStart, final int anEnd) {
    int tmpPos = aStart;
    while (tmpPos < anEnd) {
      final char tmpChar = aText.charAt(tmpPos);
      if (tmpChar == '\\') {
        tmpPos++;
        if (tmpPos < anEnd && aText.charAt(tmpPos) == '\n') {
          tmpPos = skipBlanks(aText, tmpPos + 1, anEnd) - 1;
        }
      } else if (tmpChar == '=' || tmpChar == ':' || isBlank(tmpChar)) {
        return tmpPos;
      }
      tmpPos++;
    }
    return anEnd;
  }

  private static int findValueStart(final String aText, final int aKeyEnd, final int anEnd) {
    int tmpPos = skipBlanksAndContinuations(aText, aKeyEnd, anEnd);
    if (tmpPos < anEnd && (aText.charAt(tmpPos) == '=' || aText.charAt(tmpPos) == ':')) {
      tmpPos = skipBlanksAndContinuations(aText, tmpPos + 1, anEnd);
    }
    return tmpPos;
  }

  private static int skipBlanksAndContinuations(final String aText, final int aStart, final int anEnd) {
    int tmpPos = skipBlanks(aText, aStart, anEnd);
    while (tmpPos + 1 < anEnd && aText.charAt(tmpPos) == '\\' && aText.charAt(tmpPos + 1) == '\n') {
      tmpPos = skipBlanks(aText, tmpPos + 2, anEnd);
    }
    return tmpPos;
  }

  private static int skipBlanks(final String aText, final int aStart, final int anEnd) {
    int tmpPos = aStart;
    while (tmpPos < anEnd && isBlank(aText.charAt(tmpPos))) {
      tmpPos++;
    }
    return tmpPos;
  }

  private static boolean isBlank(final char aChar) {
    return aChar == ' ' || aChar == '\t' || aChar == '\f';
  }

  private static boolean isComment(final String aText, final int aPos) {
    return aText.charAt(aPos) == '#' || aText.charAt(aPos) == '!';
  }

  private static int lineEnd(final String aText, final int aFrom) {
    final int tmpEnd = aText.indexOf('\n', aFrom);
    return tmpEnd < 0 ? aText.length() : tmpEnd;
  }

  /**
   * An even number of backslashes at the end is only an escaped text.
   */
  private static boolean isContinued(final String aText, final int aStart, final int anEnd) {
    int tmpPos = anEnd - 1;
    while (tmpPos >= aStart && aText.charAt(tmpPos) == '\\') {
      tmpPos--;
    }
    return (anEnd - 1 - tmpPos) % 2 == 1;
  }

  /**
   * This class should not be instantiated.
   */
  private ConfigParser() {
    // nothing
  }

  /**
   * Converts the text to the value seen by the engine.
   */
  private static final class Unescaper {
    private final StringBuilder result = new StringBuilder();
    private String invalidEscape;

    private Unescaper(final String aText) {
      int i = 0;
      while (i < aText.length()) {
        final char tmpChar = aText.charAt(i);
        i++;
        if (tmpChar != '\\') {
          result.append(tmpChar);
        } else if (i < aText.length()) {
          final char tmpEscaped = aText.charAt(i);
          i++;
          if (tmpEscaped == '\n') {
            i = skipBlanks(aText, i, aText.length());
          } else if (tmpEscaped == 'u') {
            i += appendUnicode(aText, i);
          } else {
            result.append(unescape(tmpEscaped));
          }
        }
      }
    }

    private int appendUnicode(final String aText, final int aPos) {
      final String tmpCode = aText.substring(aPos, Math.min(aText.length(), aPos + UNICODE_LENGTH));
      if (tmpCode.matches("[0-9a-fA-F]{4}")) {
        result.append((char) Integer.parseInt(tmpCode, 16));
        return UNICODE_LENGTH;
      }
      if (invalidEscape == null) {
        invalidEscape = "\\u" + tmpCode;
      }
      return 0;
    }

    private static char unescape(final char aChar) {
      switch (aChar) {
        case 't':
          return '\t';
        case 'n':
          return '\n';
        case 'r':
          return '\r';
        case 'f':
          return '\f';
        default:
          return aChar;
      }
    }
  }
}
