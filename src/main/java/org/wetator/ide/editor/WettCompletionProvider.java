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

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.fife.ui.autocomplete.BasicCompletion;
import org.fife.ui.autocomplete.Completion;
import org.fife.ui.autocomplete.DefaultCompletionProvider;
import org.wetator.core.CommandDescriptor;
import org.wetator.core.ParameterDescriptor;
import org.wetator.ide.language.CommandCatalog;
import org.wetator.ide.language.WettCommand;
import org.wetator.ide.language.WettParameter;
import org.wetator.ide.language.WettParser;

/**
 * The suggestions for wett files: commands, modules, variables and values already used for the same kind of parameter.
 *
 * @author rbri
 */
public final class WettCompletionProvider extends DefaultCompletionProvider {

  private static final String VARIABLE_START = "${";
  private static final int DEFAULT_COMMAND_WIDTH = 20;

  private final CommandCatalog catalog;
  private final File directory;

  /**
   * The constructor.
   *
   * @param aCatalog the available commands
   * @param aDirectory the directory of the script; may be null
   */
  public WettCompletionProvider(final CommandCatalog aCatalog, final File aDirectory) {
    super();
    catalog = aCatalog;
    directory = aDirectory;
  }

  @Override
  public String getAlreadyEnteredText(final JTextComponent aComponent) {
    final Position tmpPosition = getPosition(aComponent);
    return tmpPosition == null ? null : tmpPosition.entered;
  }

  @Override
  public boolean isAutoActivateOkay(final JTextComponent aComponent, final int anOffset) {
    // the caret is not updated at this point
    final Position tmpPosition = getPosition(aComponent, anOffset + 1);
    return tmpPosition != null && !tmpPosition.entered.isEmpty();
  }

  @Override
  protected List<Completion> getCompletionsImpl(final JTextComponent aComponent) {
    final List<Completion> tmpResult = new ArrayList<>();
    final Position tmpPosition = getPosition(aComponent);
    if (tmpPosition == null) {
      return tmpResult;
    }

    if (tmpPosition.entered.startsWith(VARIABLE_START)) {
      for (final String tmpVariable : catalog.getVariables()) {
        addValue(tmpResult, VARIABLE_START + tmpVariable + "}", tmpPosition.entered, "variable");
      }
    } else if (tmpPosition.column == 0) {
      addCommands(tmpResult, aComponent.getText(), tmpPosition.entered);
    } else {
      addParameterValues(tmpResult, aComponent.getText(), tmpPosition);
    }
    return tmpResult;
  }

  private void addCommands(final List<Completion> aResult, final String aText, final String anEntered) {
    final String tmpEntered = WettParser.normalizeCommandName(anEntered);
    final int tmpWidth = getCommandWidth(aText);

    // the ones starting with the text first
    for (final boolean tmpStart : new boolean[] { true, false }) {
      for (final CommandDescriptor tmpCommand : catalog.getCommands()) {
        final String tmpName = tmpCommand.getName();
        if (tmpName.contains(tmpEntered) && tmpName.startsWith(tmpEntered) == tmpStart) {
          String tmpReplacement = tmpName;
          if (tmpCommand.getParameterCount() > 0) {
            tmpReplacement = StringUtils.rightPad(tmpName, tmpWidth);
            tmpReplacement += tmpReplacement.endsWith(" ") ? "|| " : " || ";
          }
          aResult.add(new CommandCompletion(this, tmpName, tmpReplacement, createSummary(tmpCommand)));
        }
      }
    }
  }

  private String createSummary(final CommandDescriptor aCommand) {
    final StringBuilder tmpSummary = new StringBuilder("<html><b>")
        .append(StringEscapeUtils.escapeHtml4(catalog.getSignature(aCommand))).append("</b>");
    if (aCommand.getDescription() != null) {
      tmpSummary.append("<p>").append(StringEscapeUtils.escapeHtml4(aCommand.getDescription())).append("</p>");
    }
    return tmpSummary.toString();
  }

  /**
   * Use the same column for the first separator as the rest of the file.
   */
  private static int getCommandWidth(final String aText) {
    for (final String tmpLine : aText.split("\n")) {
      final int tmpSeparator = tmpLine.indexOf(WettParser.SEPARATOR);
      if (tmpSeparator > 0 && !WettParser.isComment(tmpLine)) {
        return tmpSeparator;
      }
    }
    return DEFAULT_COMMAND_WIDTH;
  }

  private void addParameterValues(final List<Completion> aResult, final String aText, final Position aPosition) {
    final ParameterDescriptor tmpParameter = catalog.getParameter(aPosition.command, aPosition.column - 1);
    final String tmpName = tmpParameter == null ? null : tmpParameter.getName();

    if ("module-file".equals(tmpName)) {
      for (final String tmpModule : findModules()) {
        addValue(aResult, tmpModule, aPosition.entered, "module");
      }
      return;
    }
    if ("confirm-next".equals(aPosition.command) && aPosition.column == 1) {
      for (final String tmpAction : Arrays.asList("ok", "cancel")) {
        addValue(aResult, tmpAction, aPosition.entered, "action");
      }
      return;
    }
    if (tmpName == null) {
      return;
    }

    // everything already used for the same kind of parameter
    final Set<String> tmpValues = new TreeSet<>();
    for (final WettCommand tmpCommand : WettParser.parse(aText)) {
      final List<WettParameter> tmpParameters = tmpCommand.getParameters();
      for (int i = 0; i < tmpParameters.size(); i++) {
        final ParameterDescriptor tmpUsed = catalog.getParameter(tmpCommand.getName(), i);
        final String tmpText = tmpParameters.get(i).getText();
        if (tmpUsed != null && tmpName.equals(tmpUsed.getName()) && !tmpText.equals(aPosition.entered)
            && tmpText.indexOf('\n') < 0) {
          tmpValues.add(tmpText);
        }
      }
    }
    for (final String tmpValue : tmpValues) {
      addValue(aResult, tmpValue, aPosition.entered, tmpName);
    }
  }

  private void addValue(final List<Completion> aResult, final String aValue, final String anEntered,
      final String aKind) {
    if (!aValue.isEmpty() && aValue.toLowerCase(Locale.ROOT).contains(anEntered.toLowerCase(Locale.ROOT))) {
      aResult.add(new BasicCompletion(this, aValue, aKind));
    }
  }

  private Collection<String> findModules() {
    final Collection<String> tmpResult = new TreeSet<>();
    if (directory != null) {
      collectModules(directory, "", 2, tmpResult);
    }
    return tmpResult;
  }

  private static void collectModules(final File aDirectory, final String aPrefix, final int aDepth,
      final Collection<String> aResult) {
    final File[] tmpFiles = aDirectory.listFiles();
    if (tmpFiles == null) {
      return;
    }
    for (final File tmpFile : tmpFiles) {
      if (tmpFile.isDirectory()) {
        if (aDepth > 0) {
          collectModules(tmpFile, aPrefix + tmpFile.getName() + "/", aDepth - 1, aResult);
        }
      } else if (tmpFile.getName().toLowerCase(Locale.ROOT).endsWith(WettParser.FILE_EXTENSION)) {
        aResult.add(aPrefix + tmpFile.getName());
      }
    }
  }

  private static Position getPosition(final JTextComponent aComponent) {
    return getPosition(aComponent, aComponent.getCaretPosition());
  }

  private static Position getPosition(final JTextComponent aComponent, final int anOffset) {
    final String tmpText;
    try {
      tmpText = aComponent.getDocument().getText(0, anOffset);
    } catch (final BadLocationException e) {
      return null;
    }

    // collect the start of continued commands also
    int tmpStart = tmpText.lastIndexOf('\n') + 1;
    while (tmpStart > 0) {
      final int tmpPrevious = tmpText.lastIndexOf('\n', tmpStart - 2) + 1;
      if (!WettParser.isContinued(tmpText.substring(tmpPrevious, tmpStart - 1))) {
        break;
      }
      tmpStart = tmpPrevious;
    }

    final String tmpLine = tmpText.substring(tmpStart);
    if (WettParser.isComment(tmpLine)) {
      return null;
    }

    final int tmpColumn = StringUtils.countMatches(tmpLine, WettParser.SEPARATOR);
    String tmpEntered = tmpLine;
    if (tmpColumn > 0) {
      tmpEntered = tmpLine.substring(tmpLine.lastIndexOf(WettParser.SEPARATOR) + WettParser.SEPARATOR.length());
    }
    // only the current line can be replaced
    tmpEntered = StringUtils.stripStart(tmpEntered.substring(tmpEntered.lastIndexOf('\n') + 1), null);
    final int tmpVariable = tmpEntered.lastIndexOf(VARIABLE_START);
    if (tmpVariable >= 0 && tmpEntered.indexOf('}', tmpVariable) < 0) {
      tmpEntered = tmpEntered.substring(tmpVariable);
    }

    final String tmpCommand = tmpColumn == 0 ? "" : StringUtils.substringBefore(tmpLine, WettParser.SEPARATOR);
    return new Position(WettParser.normalizeCommandName(tmpCommand), tmpColumn, tmpEntered);
  }

  /**
   * The place inside the script the suggestions are requested for.
   */
  private static final class Position {
    private final String command;
    private final int column;
    private final String entered;

    private Position(final String aCommand, final int aColumn, final String anEntered) {
      command = aCommand;
      column = aColumn;
      entered = anEntered;
    }
  }

  /**
   * Show only the name but insert the separator also.
   */
  private static final class CommandCompletion extends BasicCompletion {
    private final String name;

    private CommandCompletion(final WettCompletionProvider aProvider, final String aName, final String aReplacement,
        final String aSummary) {
      super(aProvider, aReplacement, null, aSummary);
      name = aName;
    }

    @Override
    public String getInputText() {
      return name;
    }

    @Override
    public String toString() {
      return name;
    }
  }
}
