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
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.junit.Assert;
import org.junit.Test;
import org.wetator.ide.language.CommandCatalog;

/**
 * @author rbri
 */
public class WettTokenMakerTest {

  private final WettTokenMaker tokenMaker = new WettTokenMaker(CommandCatalog.createDefault());

  private String getTokens(final String aLine, final int anInitialType) {
    final StringBuilder tmpResult = new StringBuilder();
    // use an offset to detect mixed up positions
    final Segment tmpSegment = new Segment(("xyz" + aLine).toCharArray(), 3, aLine.length());
    final StringBuilder tmpText = new StringBuilder();
    Token tmpToken = tokenMaker.getTokenList(tmpSegment, anInitialType, 100);
    int tmpOffset = 100;
    while (tmpToken != null && tmpToken.isPaintable()) {
      Assert.assertEquals(tmpOffset, tmpToken.getOffset());
      tmpOffset += tmpToken.length();
      tmpText.append(tmpToken.getLexeme());
      if (tmpToken.getType() != TokenTypes.WHITESPACE) {
        tmpResult.append('[').append(tmpToken.getLexeme()).append(']');
      }
      tmpToken = tmpToken.getNextToken();
    }
    Assert.assertEquals("There are gaps", aLine, tmpText.toString());
    return tmpResult.toString();
  }

  private int getType(final String aLine, final int anIndex) {
    Token tmpToken = tokenMaker.getTokenList(new Segment(aLine.toCharArray(), 0, aLine.length()), 0, 0);
    for (int i = 0; i < anIndex; i++) {
      tmpToken = tmpToken.getNextToken();
    }
    return tmpToken.getType();
  }

  @Test
  public void tokens() {
    Assert.assertEquals("[click-on][||][form][>][my name][${user}]",
        getTokens("  click-on  || form > my name ${user} ", 0));
    Assert.assertEquals("[assert-content][||][a > b][||][10]", getTokens("assert-content || a > b || 10", 0));
    Assert.assertEquals("[# click-on || a]", getTokens("# click-on || a", 0));
    Assert.assertEquals("", getTokens("", 0));
    Assert.assertEquals("[||][||]", getTokens(" || || ", 0));
    Assert.assertEquals("[click-on][||][${open]", getTokens("click-on || ${open", 0));
  }

  @Test
  public void types() {
    Assert.assertEquals(TokenTypes.RESERVED_WORD, getType("Click On || a", 0));
    Assert.assertEquals(TokenTypes.ERROR_IDENTIFIER, getType("Klick On || a", 0));
    Assert.assertEquals(TokenTypes.COMMENT_EOL, getType("// a", 0));
  }

  @Test
  public void continuation() {
    final String tmpFirst = "describe || a \\ ";
    final int tmpState = tokenMaker
        .getLastTokenTypeOnLine(new Segment(tmpFirst.toCharArray(), 0, tmpFirst.length()), 0);
    Assert.assertTrue(tmpState < 0);
    Assert.assertEquals("[describe][||][a][\\]", getTokens(tmpFirst, 0));
    // this is still a parameter
    Assert.assertEquals("[# text][||][b]", getTokens("# text || b", tmpState));

    final String tmpLast = "end";
    Assert.assertEquals(TokenTypes.NULL,
        tokenMaker.getLastTokenTypeOnLine(new Segment(tmpLast.toCharArray(), 0, tmpLast.length()), tmpState));
  }
}
