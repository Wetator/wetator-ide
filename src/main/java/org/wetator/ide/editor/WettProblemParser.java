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

import java.util.List;
import java.util.function.Function;

import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.parser.AbstractParser;
import org.fife.ui.rsyntaxtextarea.parser.DefaultParseResult;
import org.fife.ui.rsyntaxtextarea.parser.DefaultParserNotice;
import org.fife.ui.rsyntaxtextarea.parser.ParseResult;
import org.fife.ui.rsyntaxtextarea.parser.ParserNotice;
import org.wetator.ide.language.WettProblem;
import org.wetator.ide.theme.EditorTheme;

/**
 * Shows the problems found by a validator inside the editor.
 *
 * @author rbri
 */
public final class WettProblemParser extends AbstractParser {

  private final Function<String, List<WettProblem>> validator;

  /**
   * The constructor.
   *
   * @param aValidator returns the problems for the given text
   */
  public WettProblemParser(final Function<String, List<WettProblem>> aValidator) {
    super();
    validator = aValidator;
  }

  @Override
  public ParseResult parse(final RSyntaxDocument aDocument, final String aStyle) {
    final DefaultParseResult tmpResult = new DefaultParseResult(this);
    tmpResult.setParsedLines(0, aDocument.getDefaultRootElement().getElementCount() - 1);
    try {
      final String tmpText = aDocument.getText(0, aDocument.getLength());
      for (final WettProblem tmpProblem : validator.apply(tmpText)) {
        final DefaultParserNotice tmpNotice = new DefaultParserNotice(this, tmpProblem.getMessage(),
            tmpProblem.getLine() - 1, tmpProblem.getStartOffset(),
            Math.max(1, tmpProblem.getEndOffset() - tmpProblem.getStartOffset()));
        tmpNotice.setLevel(tmpProblem.isError() ? ParserNotice.Level.ERROR : ParserNotice.Level.WARNING);
        tmpNotice.setColor(EditorTheme.getColor(tmpProblem.isError() ? "editor.errorColor" : "editor.warningColor"));
        tmpResult.addNotice(tmpNotice);
      }
    } catch (final BadLocationException e) {
      tmpResult.setError(e);
    }
    return tmpResult;
  }
}
