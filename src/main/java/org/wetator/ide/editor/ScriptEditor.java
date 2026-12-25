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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedSet;
import java.util.function.Function;
import java.util.function.IntConsumer;

import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.autocomplete.AutoCompletion;
import org.fife.ui.autocomplete.CompletionProvider;
import org.fife.ui.autocomplete.DescWindowVisibility;
import org.fife.ui.rsyntaxtextarea.ErrorStrip;
import org.fife.ui.rsyntaxtextarea.FileLocation;
import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.TextEditorPane;
import org.fife.ui.rtextarea.GutterIconInfo;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.wetator.ide.language.CommandCatalog;
import org.wetator.ide.language.ConfigValidator;
import org.wetator.ide.language.ConfigurationLocator;
import org.wetator.ide.language.WettParser;
import org.wetator.ide.language.WettProblem;
import org.wetator.ide.language.WettValidator;
import org.wetator.ide.theme.EditorTheme;

/**
 * The editor for a single file. There is language support for wett and for configuration files.
 *
 * @author rbri
 */
public final class ScriptEditor extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(ScriptEditor.class);
  private static final char MAX_LATIN1_CHAR = 0xFF;

  private final TextEditorPane textPane;
  private final RTextScrollPane scrollPane;
  private final PageRuler pageRuler;
  private final BreakpointRuler breakpointRuler;
  private File file;
  private transient AutoCompletion autoCompletion;
  private transient Object currentCommandHighlight;
  /** The markers with the line at the time of the run; the markers are moved if the text changes. */
  private final transient Map<GutterIconInfo, Integer> results = new HashMap<>();

  /**
   * The constructor.
   *
   * @param aFile the file to edit
   * @throws IOException if the file can't be read
   */
  public ScriptEditor(final File aFile) throws IOException {
    super(new BorderLayout());
    file = aFile;

    textPane = new TextEditorPane();
    textPane.load(FileLocation.create(aFile), findEncoding());
    textPane.setTabSize(2);
    textPane.setTabsEmulated(true);
    textPane.setAntiAliasingEnabled(true);
    textPane.setCodeFoldingEnabled(false);
    textPane.setParserDelay(400);
    if (!isScript()) {
      textPane.setSyntaxEditingStyle(isConfiguration() ? SyntaxConstants.SYNTAX_STYLE_PROPERTIES_FILE
          : SyntaxConstants.SYNTAX_STYLE_NONE);
    }

    scrollPane = new RTextScrollPane(textPane);
    scrollPane.setIconRowHeaderEnabled(true);
    add(scrollPane, BorderLayout.CENTER);
    EditorTheme.apply(textPane, scrollPane);

    pageRuler = new PageRuler(textPane);
    pageRuler.setBackground(scrollPane.getGutter().getBackground());
    breakpointRuler = new BreakpointRuler(textPane);
    breakpointRuler.setBackground(pageRuler.getBackground());
    breakpointRuler.setVisible(isScript());
    final JPanel tmpIcons = new JPanel(new BorderLayout());
    tmpIcons.add(breakpointRuler, BorderLayout.LINE_START);
    tmpIcons.add(pageRuler, BorderLayout.CENTER);
    final JPanel tmpRuler = new JPanel(new BorderLayout());
    tmpRuler.add(tmpIcons, BorderLayout.LINE_START);
    tmpRuler.add(scrollPane.getGutter(), BorderLayout.CENTER);
    scrollPane.setRowHeaderView(tmpRuler);

    final ErrorStrip tmpErrorStrip = new ErrorStrip(textPane);
    final Color tmpCaretColor = EditorTheme.getColor("editor.lineNumberForeground");
    if (tmpCaretColor != null) {
      tmpErrorStrip.setCaretMarkerColor(tmpCaretColor);
    }
    add(tmpErrorStrip, BorderLayout.LINE_END);
  }

  private Charset findEncoding() throws IOException {
    if (isConfiguration()) {
      // the engine reads the configuration the same way
      return StandardCharsets.ISO_8859_1;
    }
    if (!isScript()) {
      try {
        Files.readString(file.toPath(), StandardCharsets.UTF_8);
      } catch (final CharacterCodingException e) {
        // with this one nothing gets lost during save
        return StandardCharsets.ISO_8859_1;
      }
    }
    return StandardCharsets.UTF_8;
  }

  /**
   * @param aListener informed if the user clicks on the ruler beside of an executed command; gets the line (starting
   *        with 1) as it was during the run
   */
  public void setResultListener(final IntConsumer aListener) {
    final MouseAdapter tmpMouseListener = new MouseAdapter() {
      @Override
      public void mouseClicked(final MouseEvent anEvent) {
        final int tmpLine = SwingUtilities.isLeftMouseButton(anEvent) ? getResultLine(anEvent.getY()) : 0;
        if (tmpLine > 0) {
          aListener.accept(tmpLine);
        }
      }
    };
    // the icons and the line numbers
    for (final Component tmpComponent : scrollPane.getGutter().getComponents()) {
      tmpComponent.addMouseListener(tmpMouseListener);
    }
  }

  /**
   * @param aListener informed if the user clicks on the icon for one of the pages
   */
  public void setPageListener(final IPageListener aListener) {
    pageRuler.setListener(aListener);
  }

  /**
   * @param aListener informed if the user has changed the breakpoints
   */
  public void setBreakpointListener(final Runnable aListener) {
    breakpointRuler.setListener(aListener);
  }

  /**
   * Sets or removes the breakpoint for the command at the caret.
   *
   * @return false if there is no command
   */
  public boolean toggleBreakpoint() {
    return isScript() && breakpointRuler.toggle(textPane.getCaretLineNumber() + 1);
  }

  /**
   * @return the lines (starting with 1) with a breakpoint
   */
  public SortedSet<Integer> getBreakpoints() {
    return breakpointRuler.getLines();
  }

  /**
   * @param aLines the lines (starting with 1)
   */
  public void setBreakpoints(final Collection<Integer> aLines) {
    breakpointRuler.setLines(aLines);
  }

  private int getResultLine(final int anY) {
    try {
      final int tmpLine = textPane.getLineOfOffset(textPane.viewToModel2D(new Point(0, anY)));
      // the area below the last line
      if (anY >= textPane.yForLine(tmpLine) + textPane.getLineHeight()) {
        return 0;
      }
      for (final Map.Entry<GutterIconInfo, Integer> tmpResult : results.entrySet()) {
        if (textPane.getLineOfOffset(tmpResult.getKey().getMarkedOffset()) == tmpLine) {
          return tmpResult.getValue();
        }
      }
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the line at " + anY, e);
    }
    return 0;
  }

  /**
   * Connects the editor with the available commands.
   *
   * @param aCatalog the available commands
   */
  public void setCatalog(final CommandCatalog aCatalog) {
    final File tmpDirectory = file.getAbsoluteFile().getParentFile();
    if (isScript()) {
      ((RSyntaxDocument) textPane.getDocument()).setSyntaxStyle(new WettTokenMaker(aCatalog));
      textPane.setMarkOccurrences(true);
      final WettValidator tmpValidator = new WettValidator(aCatalog);
      setLanguageSupport(new WettCompletionProvider(aCatalog, tmpDirectory),
          aText -> tmpValidator.validate(aText, tmpDirectory));
    } else if (isVariablesFile()) {
      // there is nothing to suggest
      setLanguageSupport(null, new ConfigValidator(tmpDirectory, true)::validate);
    } else if (isConfiguration()) {
      setLanguageSupport(new ConfigCompletionProvider(tmpDirectory),
          new ConfigValidator(tmpDirectory, false)::validate);
    }
    textPane.repaint();
  }

  private void setLanguageSupport(final CompletionProvider aProvider,
      final Function<String, List<WettProblem>> aValidator) {
    textPane.clearParsers();
    textPane.addParser(new WettProblemParser(aValidator));

    if (autoCompletion != null) {
      autoCompletion.uninstall();
      autoCompletion = null;
    }
    if (aProvider == null) {
      return;
    }
    autoCompletion = new AutoCompletion(aProvider);
    autoCompletion.setAutoCompleteSingleChoices(false);
    autoCompletion.setAutoActivationEnabled(true);
    autoCompletion.setAutoActivationDelay(250);
    autoCompletion.setDescWindowVisibility(DescWindowVisibility.ALWAYS);
    autoCompletion.setChoicesWindowSize(360, 220);
    autoCompletion.setDescriptionWindowSize(360, 140);
    autoCompletion.install(textPane);
  }

  /**
   * @return the file
   */
  public File getFile() {
    return file;
  }

  /**
   * @return true if this is a wett file
   */
  public boolean isScript() {
    return file.getName().toLowerCase(Locale.ROOT).endsWith(WettParser.FILE_EXTENSION);
  }

  /**
   * @return true if this is a configuration or a variables file
   */
  public boolean isConfiguration() {
    return ConfigurationLocator.isConfiguration(file);
  }

  private boolean isVariablesFile() {
    return file.getName().toLowerCase(Locale.ROOT).endsWith(ConfigurationLocator.VARIABLES_FILE_EXTENSION);
  }

  /**
   * @return the text component
   */
  public TextEditorPane getTextPane() {
    return textPane;
  }

  /**
   * @return true if there are unsaved changes
   */
  public boolean isDirty() {
    return textPane.isDirty();
  }

  /**
   * @throws IOException if the file can't be written
   */
  public void save() throws IOException {
    if (isConfiguration()) {
      escapeUnsupportedChars();
    }
    textPane.save();
  }

  /**
   * All the other chars are not part of the encoding and would be replaced by a question mark.
   */
  private void escapeUnsupportedChars() {
    final CharsetEncoder tmpEncoder = Charset.forName(textPane.getEncoding()).newEncoder();
    final String tmpText = textPane.getText();
    if (tmpEncoder.canEncode(tmpText)) {
      return;
    }
    textPane.beginAtomicEdit();
    try {
      for (int i = tmpText.length() - 1; i >= 0; i--) {
        final char tmpChar = tmpText.charAt(i);
        if (tmpChar > MAX_LATIN1_CHAR) {
          textPane.replaceRange(String.format("\\u%04X", (int) tmpChar), i, i + 1);
        }
      }
    } finally {
      textPane.endAtomicEdit();
    }
  }

  /**
   * Saves the content to a different file and continues with this one.
   *
   * @param aFile the new file
   * @throws IOException if the file can't be written
   */
  public void saveAs(final File aFile) throws IOException {
    textPane.saveAs(FileLocation.create(aFile));
    file = aFile;
  }

  /**
   * Reads the file again if it was changed on disk. The caret stays at the same line. Unsaved changes are never
   * overwritten.
   *
   * @throws IOException if the file can't be read
   */
  public void reloadIfChanged() throws IOException {
    if (!isDirty() && file.isFile() && textPane.isModifiedOutsideEditor()) {
      final int tmpLine = textPane.getCaretLineNumber() + 1;
      final SortedSet<Integer> tmpBreakpoints = getBreakpoints();
      clearResults();
      textPane.reload();
      setBreakpoints(tmpBreakpoints);
      goToLine(tmpLine);
    }
  }

  /**
   * @param aLine the line (starting with 1)
   */
  public void goToLine(final int aLine) {
    try {
      final int tmpLine = Math.max(0, Math.min(aLine, textPane.getLineCount()) - 1);
      textPane.setCaretPosition(textPane.getLineStartOffset(tmpLine));
    } catch (final BadLocationException e) {
      LOG.debug("Can't go to line " + aLine, e);
    }
  }

  /**
   * Goes to a command of the last run; works also if there are changes since the run.
   *
   * @param aLine the line (starting with 1) as it was during the run
   */
  public void goToResult(final int aLine) {
    int tmpLine = aLine;
    try {
      for (final Map.Entry<GutterIconInfo, Integer> tmpResult : results.entrySet()) {
        if (tmpResult.getValue() == aLine) {
          tmpLine = textPane.getLineOfOffset(tmpResult.getKey().getMarkedOffset()) + 1;
        }
      }
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the command of line " + aLine, e);
    }
    goToLine(tmpLine);
  }

  /**
   * Marks the command that is executed next.
   *
   * @param aLine the line (starting with 1); 0 removes the mark
   */
  public void setCurrentCommand(final int aLine) {
    if (currentCommandHighlight != null) {
      textPane.removeLineHighlight(currentCommandHighlight);
      currentCommandHighlight = null;
      textPane.setHighlightCurrentLine(true);
    }
    if (aLine > 0 && aLine <= textPane.getLineCount()) {
      goToLine(aLine);
      try {
        final Color tmpColor = EditorTheme.getColor("editor.currentCommandBackground");
        currentCommandHighlight = textPane.addLineHighlight(aLine - 1, tmpColor == null ? Color.ORANGE : tmpColor);
        // the color of the caret line would hide this one
        textPane.setHighlightCurrentLine(false);
      } catch (final BadLocationException e) {
        LOG.debug("Can't highlight line " + aLine, e);
      }
    }
  }

  /**
   * Shows the result of a command.
   *
   * @param aLine the line (starting with 1)
   * @param anIcon the icon
   * @param aToolTip the tool tip
   */
  public void setResult(final int aLine, final Icon anIcon, final String aToolTip) {
    if (aLine > 0 && aLine <= textPane.getLineCount()) {
      try {
        results.put(scrollPane.getGutter().addLineTrackingIcon(aLine - 1, anIcon, aToolTip), aLine);
      } catch (final BadLocationException e) {
        LOG.debug("Can't mark line " + aLine, e);
      }
    }
  }

  /**
   * Shows the icons for the pages of a command.
   *
   * @param aLine the line (starting with 1)
   * @param aBeforeFlag true if there is a page before the command
   * @param anAfterFlag true if there is a page after the command
   */
  public void setPages(final int aLine, final boolean aBeforeFlag, final boolean anAfterFlag) {
    if (aLine > 0 && aLine <= textPane.getLineCount()) {
      pageRuler.setPages(aLine, aBeforeFlag, anAfterFlag);
    }
  }

  /**
   * Removes all the results of the last run.
   */
  public void clearResults() {
    setCurrentCommand(0);
    scrollPane.getGutter().removeAllTrackingIcons();
    results.clear();
    pageRuler.clear();
  }
}
