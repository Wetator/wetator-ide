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


package org.wetator.ide.editor;

import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMakerBase;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.wetator.core.ParameterDescriptor;
import org.wetator.core.ParameterDescriptor.ParameterType;
import org.wetator.ide.language.CommandCatalog;
import org.wetator.ide.language.WettParser;

/**
 * The syntax highlighting for wett files.
 *
 * @author rbri
 */
public final class WettTokenMaker extends TokenMakerBase {

  // the state at the end of a continued line; internal token types have to be negative
  private static final int STATE_COMMENT = -1;
  private static final int STATE_FIRST_COLUMN = -2;

  private static final String VARIABLE_START = "${";

  private final CommandCatalog catalog;

  /**
   * The constructor.
   *
   * @param aCatalog the available commands
   */
  public WettTokenMaker(final CommandCatalog aCatalog) {
    super();
    catalog = aCatalog;
  }

  @Override
  public Token getTokenList(final Segment aText, final int anInitialTokenType, final int aStartOffset) {
    resetTokenList();

    final String tmpLine = aText.toString();
    final Line tmpContext = new Line(aText, aStartOffset);
    final boolean tmpContinued = WettParser.isContinued(tmpLine);

    if (anInitialTokenType == STATE_COMMENT
        || anInitialTokenType > STATE_COMMENT && WettParser.isComment(tmpLine)) {
      tmpContext.add(tmpLine.length(), TokenTypes.COMMENT_EOL);
      tmpContext.finish(tmpContinued, STATE_COMMENT);
      return firstToken;
    }

    int tmpColumn = anInitialTokenType <= STATE_FIRST_COLUMN ? STATE_FIRST_COLUMN - anInitialTokenType : 0;
    final int tmpContentEnd = tmpContinued ? tmpLine.lastIndexOf(WettParser.CONTINUATION) : tmpLine.length();
    String tmpCommandName = "";

    int tmpPos = 0;
    while (tmpPos < tmpContentEnd) {
      int tmpSeparator = tmpLine.indexOf(WettParser.SEPARATOR, tmpPos);
      if (tmpSeparator < 0 || tmpSeparator >= tmpContentEnd) {
        tmpSeparator = tmpContentEnd;
      }

      if (tmpColumn == 0) {
        tmpCommandName = WettParser.normalizeCommandName(tmpLine.substring(tmpPos, tmpSeparator));
        final boolean tmpKnown = catalog.getCommand(tmpCommandName) != null;
        tmpContext.addTrimmed(tmpLine, tmpSeparator, tmpKnown ? TokenTypes.RESERVED_WORD : TokenTypes.ERROR_IDENTIFIER);
      } else {
        addParameter(tmpContext, tmpLine, tmpSeparator, catalog.getParameter(tmpCommandName, tmpColumn - 1));
      }

      if (tmpSeparator < tmpContentEnd) {
        tmpContext.add(tmpSeparator + WettParser.SEPARATOR.length(), TokenTypes.SEPARATOR);
        tmpColumn++;
      }
      tmpPos = tmpContext.position;
    }

    if (tmpContinued) {
      tmpContext.add(tmpContentEnd + 1, TokenTypes.SEPARATOR);
      tmpContext.add(tmpLine.length(), TokenTypes.WHITESPACE);
    }
    tmpContext.finish(tmpContinued, STATE_FIRST_COLUMN - tmpColumn);
    return firstToken;
  }

  private static void addParameter(final Line aContext, final String aLine, final int anEnd,
      final ParameterDescriptor aParameter) {
    int tmpType = TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
    boolean tmpWPath = false;
    if (aParameter != null) {
      if (aParameter.getType() == ParameterType.LONG) {
        tmpType = TokenTypes.LITERAL_NUMBER_DECIMAL_INT;
      }
      tmpWPath = aParameter.getName().contains("wpath");
    }

    while (aContext.position < anEnd) {
      final int tmpVariable = aLine.indexOf(VARIABLE_START, aContext.position);
      final int tmpVariableEnd = tmpVariable < 0 ? -1 : aLine.indexOf('}', tmpVariable);
      final boolean tmpFound = tmpVariableEnd >= 0 && tmpVariableEnd < anEnd;

      final int tmpTextEnd = tmpFound ? tmpVariable : anEnd;
      while (aContext.position < tmpTextEnd) {
        int tmpSplit = tmpWPath ? aLine.indexOf('>', aContext.position) : -1;
        if (tmpSplit < 0 || tmpSplit >= tmpTextEnd) {
          tmpSplit = tmpTextEnd;
        }
        aContext.addTrimmed(aLine, tmpSplit, tmpType);
        if (tmpSplit < tmpTextEnd) {
          aContext.add(tmpSplit + 1, TokenTypes.OPERATOR);
        }
      }
      if (tmpFound) {
        aContext.add(tmpVariableEnd + 1, TokenTypes.VARIABLE);
      }
    }
  }

  @Override
  public String[] getLineCommentStartAndEnd(final int aLanguageIndex) {
    return new String[] { "#", null };
  }

  @Override
  public boolean getMarkOccurrencesOfTokenType(final int aType) {
    return aType == TokenTypes.VARIABLE;
  }

  /**
   * Helper to add the tokens without any gap.
   */
  private final class Line {
    private final Segment segment;
    private final int documentOffset;
    private int position;

    private Line(final Segment aSegment, final int aDocumentOffset) {
      segment = aSegment;
      documentOffset = aDocumentOffset;
    }

    private void add(final int anEnd, final int aType) {
      if (anEnd > position) {
        addToken(segment, segment.offset + position, segment.offset + anEnd - 1, aType, documentOffset + position);
        position = anEnd;
      }
    }

    private void addTrimmed(final String aLine, final int anEnd, final int aType) {
      int tmpStart = position;
      while (tmpStart < anEnd && Character.isWhitespace(aLine.charAt(tmpStart))) {
        tmpStart++;
      }
      add(tmpStart, TokenTypes.WHITESPACE);
      int tmpEnd = anEnd;
      while (tmpEnd > position && Character.isWhitespace(aLine.charAt(tmpEnd - 1))) {
        tmpEnd--;
      }
      add(tmpEnd, aType);
      add(anEnd, TokenTypes.WHITESPACE);
    }

    private void finish(final boolean aContinuedFlag, final int aState) {
      if (aContinuedFlag) {
        final int tmpEnd = segment.offset + position;
        addToken(segment, tmpEnd, tmpEnd - 1, aState, documentOffset + position);
      } else {
        addNullToken();
      }
    }
  }
}
