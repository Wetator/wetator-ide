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

/**
 * A single property read from a configuration file together with the position inside the text.
 *
 * @author rbri
 */
public final class ConfigEntry {

  private final String key;
  private final String value;
  private final int line;
  private final int keyStart;
  private final int keyEnd;
  private final int valueStart;
  private final int valueEnd;
  private final String invalidEscape;

  /**
   * The constructor.
   *
   * @param aKey the key as seen by the engine
   * @param aValue the value as seen by the engine
   * @param aLine the line (starting with 1)
   * @param aPositions the start and the end of the key followed by the start and the end of the value
   * @param anInvalidEscape the first malformed unicode escape sequence or null
   */
  ConfigEntry(final String aKey, final String aValue, final int aLine, final int[] aPositions,
      final String anInvalidEscape) {
    key = aKey;
    value = aValue;
    line = aLine;
    keyStart = aPositions[0];
    keyEnd = aPositions[1];
    valueStart = aPositions[2];
    valueEnd = aPositions[3];
    invalidEscape = anInvalidEscape;
  }

  /**
   * @return the key as seen by the engine
   */
  public String getKey() {
    return key;
  }

  /**
   * @return the value as seen by the engine; this includes the blanks at the end
   */
  public String getValue() {
    return value;
  }

  /**
   * @return the line (starting with 1)
   */
  public int getLine() {
    return line;
  }

  /**
   * @return the offset of the first char of the key
   */
  public int getKeyStart() {
    return keyStart;
  }

  /**
   * @return the offset after the last char of the key
   */
  public int getKeyEnd() {
    return keyEnd;
  }

  /**
   * @return the offset of the first char of the value
   */
  public int getValueStart() {
    return valueStart;
  }

  /**
   * @return the offset after the last char of the value
   */
  public int getValueEnd() {
    return valueEnd;
  }

  /**
   * @return the first malformed unicode escape sequence or null
   */
  public String getInvalidEscape() {
    return invalidEscape;
  }
}
