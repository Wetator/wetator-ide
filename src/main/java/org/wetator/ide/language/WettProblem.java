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
 * A problem found by the {@link WettValidator}.
 *
 * @author rbri
 */
public final class WettProblem {

  private final String message;
  private final boolean error;
  private final int line;
  private final int startOffset;
  private final int endOffset;

  /**
   * The constructor.
   *
   * @param aMessage the message
   * @param anErrorFlag true if the script will fail, false for a warning
   * @param aLine the line (starting with 1)
   * @param aStartOffset the offset of the first char
   * @param anEndOffset the offset after the last char
   */
  public WettProblem(final String aMessage, final boolean anErrorFlag, final int aLine, final int aStartOffset,
      final int anEndOffset) {
    message = aMessage;
    error = anErrorFlag;
    line = aLine;
    startOffset = aStartOffset;
    endOffset = anEndOffset;
  }

  /**
   * @return the message
   */
  public String getMessage() {
    return message;
  }

  /**
   * @return true if the script will fail
   */
  public boolean isError() {
    return error;
  }

  /**
   * @return the line (starting with 1)
   */
  public int getLine() {
    return line;
  }

  /**
   * @return the offset of the first char
   */
  public int getStartOffset() {
    return startOffset;
  }

  /**
   * @return the offset after the last char
   */
  public int getEndOffset() {
    return endOffset;
  }
}
