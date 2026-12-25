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


package org.wetator.ide.theme;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.UIManager;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.RTextScrollPane;

/**
 * Makes the editor look like the rest of the application.<br>
 * The editor component does not care about the look and feel. The colors are defined in FlatLightLaf.properties; if they
 * are not available (e.g. a different look and feel is active) the editor keeps its own ones.
 *
 * @author rbri
 */
public final class EditorTheme {

  /** The package with the property files. */
  public static final String RESOURCE_PACKAGE = "org.wetator.ide.theme";

  private static final String PREFIX = "WetatorIde.";
  // looks smaller than the other ones
  private static final String SMALL_FONT_NAME = "Consolas";
  private static final int DEFAULT_FONT_SIZE = 13;
  // the generic monospaced font is Courier New on windows
  private static final String[] FONT_NAMES = { "Cascadia Mono", SMALL_FONT_NAME, "Menlo", "JetBrains Mono",
      "DejaVu Sans Mono", "Liberation Mono" };

  private static final String WIDTH_SAMPLE = "assert-content-of-page";

  private static String fontName;

  /**
   * @param aName the name; e.g. editor.errorColor
   * @return the color or null if it is not defined
   */
  public static Color getColor(final String aName) {
    return UIManager.getColor(PREFIX + aName);
  }

  /**
   * @return the font for the editor; the size fits to the font of the application
   */
  public static Font getFont() {
    final Font tmpBase = UIManager.getFont("Label.font");
    int tmpSize = tmpBase == null ? DEFAULT_FONT_SIZE : tmpBase.getSize();
    if (SMALL_FONT_NAME.equals(getFontName())) {
      tmpSize++;
    }
    return new Font(getFontName(), Font.PLAIN, tmpSize);
  }

  private static synchronized String getFontName() {
    if (fontName == null) {
      final Set<String> tmpAvailable = new HashSet<>(
          Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
      fontName = Font.MONOSPACED;
      for (final String tmpName : FONT_NAMES) {
        if (tmpAvailable.contains(tmpName)) {
          fontName = tmpName;
          break;
        }
      }
    }
    return fontName;
  }

  /**
   * @param aTextArea the text area
   * @param aScrollPane the scroll pane of the text area
   */
  public static void apply(final RSyntaxTextArea aTextArea, final RTextScrollPane aScrollPane) {
    final Font tmpFont = getFont();
    aTextArea.setSyntaxScheme(createSyntaxScheme(tmpFont));
    aTextArea.setFont(tmpFont);
    aTextArea.setMargin(new Insets(4, 6, 4, 6));

    set("editor.background", aTextArea::setBackground);
    set("editor.foreground", aTextArea::setForeground);
    set("editor.caretColor", aTextArea::setCaretColor);
    set("editor.selectionBackground", aTextArea::setSelectionColor);
    set("editor.currentLineBackground", aTextArea::setCurrentLineHighlightColor);
    set("editor.markOccurrencesBackground", aTextArea::setMarkOccurrencesColor);

    final Gutter tmpGutter = aScrollPane.getGutter();
    tmpGutter.setIconRowHeaderInheritsGutterBackground(true);
    tmpGutter.setLineNumberFont(tmpFont.deriveFont(tmpFont.getSize2D() - 1));
    set("editor.background", tmpGutter::setBackground);
    set("editor.gutterBorderColor", tmpGutter::setBorderColor);
    set("editor.lineNumberForeground", tmpGutter::setLineNumberColor);
    set("editor.currentLineNumberForeground", tmpGutter::setCurrentLineNumberColor);
    // the tabs and the split panes are already a border
    aScrollPane.setBorder(BorderFactory.createEmptyBorder());
  }

  private static SyntaxScheme createSyntaxScheme(final Font aFont) {
    final SyntaxScheme tmpScheme = new SyntaxScheme(aFont, false);
    if (getColor("editor.foreground") == null) {
      return tmpScheme;
    }

    // the parameters are the content; everything else should not distract from them
    for (int i = 0; i < tmpScheme.getStyleCount(); i++) {
      if (tmpScheme.getStyle(i) != null) {
        tmpScheme.setStyle(i, new Style(getColor("editor.foreground")));
      }
    }
    final Font tmpBold = createBold(aFont);
    setStyle(tmpScheme, "editor.commandForeground", tmpBold, TokenTypes.RESERVED_WORD);
    setStyle(tmpScheme, "editor.unknownForeground", tmpBold, TokenTypes.ERROR_IDENTIFIER);
    setStyle(tmpScheme, "editor.separatorForeground", null, TokenTypes.SEPARATOR);
    setStyle(tmpScheme, "editor.operatorForeground", null, TokenTypes.OPERATOR);
    setStyle(tmpScheme, "editor.variableForeground", null, TokenTypes.VARIABLE);
    setStyle(tmpScheme, "editor.numberForeground", null, TokenTypes.LITERAL_NUMBER_DECIMAL_INT);
    setStyle(tmpScheme, "editor.commentForeground", aFont.deriveFont(Font.ITALIC), TokenTypes.COMMENT_EOL);
    return tmpScheme;
  }

  /**
   * If there is no bold version of the font (e.g. Cascadia Mono) java makes the chars thicker and therefore wider. The
   * columns of the test are no longer aligned in this case; reduce the space between the chars to get the width of the
   * plain font again.
   *
   * @param aFont the plain font
   * @return the bold font with the same width
   */
  static Font createBold(final Font aFont) {
    final Font tmpBold = aFont.deriveFont(Font.BOLD);
    final double tmpDifference = getWidth(aFont) - getWidth(tmpBold);
    if (Math.abs(tmpDifference) < 0.01) {
      return tmpBold;
    }
    final float tmpTracking = (float) (tmpDifference / WIDTH_SAMPLE.length() / tmpBold.getSize2D());
    return tmpBold.deriveFont(Collections.singletonMap(TextAttribute.TRACKING, tmpTracking));
  }

  private static double getWidth(final Font aFont) {
    return aFont.getStringBounds(WIDTH_SAMPLE, new FontRenderContext(null, true, true)).getWidth();
  }

  private static void setStyle(final SyntaxScheme aScheme, final String aColorName, final Font aFont,
      final int aTokenType) {
    aScheme.setStyle(aTokenType, new Style(getColor(aColorName), null, aFont));
  }

  private static void set(final String aName, final Consumer<Color> aSetter) {
    final Color tmpColor = getColor(aName);
    if (tmpColor != null) {
      aSetter.accept(tmpColor);
    }
  }

  /**
   * This class should not be instantiated.
   */
  private EditorTheme() {
    // nothing
  }
}
