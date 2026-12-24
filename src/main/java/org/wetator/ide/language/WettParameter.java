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
 * One parameter of a {@link WettCommand} together with its position inside the text.
 *
 * @author rbri
 */
public final class WettParameter {

  private final String text;
  private final int startOffset;
  private final int endOffset;

  /**
   * The constructor.
   *
   * @param aText the (trimmed) text of the parameter
   * @param aStartOffset the offset of the first char
   * @param anEndOffset the offset after the last char
   */
  public WettParameter(final String aText, final int aStartOffset, final int anEndOffset) {
    text = aText;
    startOffset = aStartOffset;
    endOffset = anEndOffset;
  }

  /**
   * @return the text
   */
  public String getText() {
    return text;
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
