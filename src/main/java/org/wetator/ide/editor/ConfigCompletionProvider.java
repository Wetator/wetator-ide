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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.fife.ui.autocomplete.BasicCompletion;
import org.fife.ui.autocomplete.Completion;
import org.fife.ui.autocomplete.DefaultCompletionProvider;
import org.wetator.ide.language.ConfigEntry;
import org.wetator.ide.language.ConfigParser;
import org.wetator.ide.language.ConfigProperty;
import org.wetator.ide.language.ConfigProperty.Type;

/**
 * The suggestions for configuration files: the names of the properties and the values.
 *
 * @author rbri
 */
public final class ConfigCompletionProvider extends DefaultCompletionProvider {

  private final File directory;

  /**
   * The constructor.
   *
   * @param aDirectory the directory of the configuration
   */
  public ConfigCompletionProvider(final File aDirectory) {
    super();
    directory = aDirectory;
  }

  @Override
  public String getAlreadyEnteredText(final JTextComponent aComponent) {
    final Position tmpPosition = getPosition(aComponent, aComponent.getCaretPosition());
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
    final Position tmpPosition = getPosition(aComponent, aComponent.getCaretPosition());
    if (tmpPosition == null) {
      return tmpResult;
    }
    if (tmpPosition.property == null) {
      addProperties(tmpResult, aComponent, tmpPosition.entered);
    } else {
      addValues(tmpResult, tmpPosition);
    }
    return tmpResult;
  }

  private void addProperties(final List<Completion> aResult, final JTextComponent aComponent, final String anEntered) {
    final String tmpText = aComponent.getText();
    final int tmpCaret = aComponent.getCaretPosition();
    final Set<String> tmpDefined = new HashSet<>();
    final List<String> tmpConnections = new ArrayList<>();
    for (final ConfigEntry tmpEntry : ConfigParser.parse(tmpText)) {
      if (tmpCaret < tmpEntry.getKeyStart() || tmpCaret > tmpEntry.getKeyEnd()) {
        tmpDefined.add(tmpEntry.getKey());
      }
      if (ConfigProperty.DB_CONNECTIONS.equals(tmpEntry.getKey())) {
        for (final String tmpName : tmpEntry.getValue().split(",")) {
          if (!tmpName.isBlank()) {
            tmpConnections.add(tmpName.trim());
          }
        }
      }
    }

    // only replace the name if there is already a value
    final int tmpLineEnd = tmpText.indexOf('\n', tmpCaret);
    final String tmpRest = tmpText.substring(tmpCaret, tmpLineEnd < 0 ? tmpText.length() : tmpLineEnd);
    final String tmpSeparator = tmpRest.isBlank() ? " = " : "";

    final List<ConfigProperty> tmpProperties = new ArrayList<>(ConfigProperty.getProperties());
    for (final String tmpConnection : tmpConnections) {
      for (final String tmpPart : ConfigProperty.DB_PARTS) {
        tmpProperties.add(ConfigProperty.find(ConfigProperty.DB_PREFIX + tmpConnection + "." + tmpPart));
      }
    }
    for (final ConfigProperty tmpProperty : tmpProperties) {
      if (!tmpDefined.contains(tmpProperty.getName()) && contains(tmpProperty.getName(), anEntered)) {
        aResult.add(new NamedCompletion(this, tmpProperty.getName(), tmpProperty.getName() + tmpSeparator,
            createSummary(tmpProperty)));
      }
    }
    if (contains(ConfigProperty.MIME_TYPE_PREFIX, anEntered)) {
      aResult.add(new NamedCompletion(this, ConfigProperty.MIME_TYPE_PREFIX + "...", ConfigProperty.MIME_TYPE_PREFIX,
          "<html><b>" + ConfigProperty.MIME_TYPE_PREFIX + "<i>extension</i></b>"
              + "<p>The mime type for uploaded files with this extension.</p>"));
    }
  }

  private static String createSummary(final ConfigProperty aProperty) {
    final StringBuilder tmpSummary = new StringBuilder("<html><b>").append(aProperty.getName()).append("</b><p>")
        .append(StringEscapeUtils.escapeHtml4(aProperty.getDescription())).append("</p>");
    if (aProperty.getDefaultValue() != null) {
      tmpSummary.append("<p>Default: ").append(StringEscapeUtils.escapeHtml4(aProperty.getDefaultValue()))
          .append("</p>");
    }
    return tmpSummary.toString();
  }

  private void addValues(final List<Completion> aResult, final Position aPosition) {
    final ConfigProperty tmpProperty = aPosition.property;
    final Type tmpType = tmpProperty.getType();

    List<String> tmpValues = tmpProperty.getSuggestions();
    if (tmpType == Type.BOOLEAN) {
      tmpValues = Arrays.asList("true", "false");
    } else if (tmpType == Type.FILE || tmpType == Type.FILES || tmpType == Type.DIRECTORY) {
      tmpValues = findFiles(aPosition.entered, tmpType);
    } else if (tmpValues.isEmpty() && tmpProperty.getDefaultValue() != null) {
      tmpValues = Arrays.asList(tmpProperty.getDefaultValue());
    }
    for (final String tmpValue : tmpValues) {
      if (!aPosition.used.contains(tmpValue.toLowerCase(Locale.ROOT)) && contains(tmpValue, aPosition.entered)
          && !tmpValue.equals(aPosition.entered)) {
        aResult.add(new BasicCompletion(this, tmpValue, null, createSummary(tmpProperty)));
      }
    }
  }

  /**
   * Only the next level is listed; the folders are ending with a slash.
   */
  private List<String> findFiles(final String anEntered, final Type aType) {
    final String tmpPrefix = anEntered.substring(0, anEntered.lastIndexOf('/') + 1);
    File tmpDirectory = new File(tmpPrefix);
    if (!tmpDirectory.isAbsolute()) {
      tmpDirectory = new File(directory, tmpPrefix);
    }

    final List<String> tmpResult = new ArrayList<>();
    if (!tmpPrefix.isEmpty() && tmpPrefix.replace("../", "").isEmpty() || tmpPrefix.isEmpty()) {
      tmpResult.add(tmpPrefix + "../");
    }
    final File[] tmpFiles = tmpDirectory.listFiles();
    if (tmpFiles != null) {
      Arrays.sort(tmpFiles);
      for (final File tmpFile : tmpFiles) {
        final boolean tmpWanted = tmpFile.isDirectory() || aType == Type.FILE
            || aType == Type.FILES && tmpFile.getName().toLowerCase(Locale.ROOT).endsWith(".xsl");
        // a comma or a backslash needs a special handling
        if (tmpWanted && !tmpFile.isHidden() && StringUtils.containsNone(tmpFile.getName(), ',', '\\')) {
          tmpResult.add(tmpPrefix + tmpFile.getName() + (tmpFile.isDirectory() ? "/" : ""));
        }
      }
    }
    return tmpResult;
  }

  private static boolean contains(final String aText, final String aPart) {
    return aText.toLowerCase(Locale.ROOT).contains(aPart.toLowerCase(Locale.ROOT));
  }

  private static Position getPosition(final JTextComponent aComponent, final int anOffset) {
    final String tmpText;
    try {
      tmpText = aComponent.getDocument().getText(0, anOffset);
    } catch (final BadLocationException e) {
      return null;
    }

    // collect the start of continued properties also
    int tmpStart = tmpText.lastIndexOf('\n') + 1;
    while (tmpStart > 0) {
      final int tmpPrevious = tmpText.lastIndexOf('\n', tmpStart - 2) + 1;
      final String tmpLine = tmpText.substring(tmpPrevious, tmpStart - 1);
      if (ConfigParser.isComment(tmpLine) || !ConfigParser.isContinued(tmpLine)) {
        break;
      }
      tmpStart = tmpPrevious;
    }

    final String tmpLine = tmpText.substring(tmpStart);
    if (ConfigParser.isComment(tmpLine)) {
      return null;
    }
    final int tmpValueStart = ConfigParser.findValueStart(tmpLine);
    if (tmpValueStart < 0) {
      return new Position(null, StringUtils.stripStart(tmpLine, null), new HashSet<>());
    }

    final ConfigProperty tmpProperty = ConfigProperty
        .find(tmpLine.substring(0, ConfigParser.findKeyEnd(tmpLine)).trim());
    if (tmpProperty == null) {
      return null;
    }
    String tmpEntered = tmpLine.substring(tmpValueStart);
    final Set<String> tmpUsed = new HashSet<>();
    if (tmpProperty.isList()) {
      final int tmpSeparator = tmpEntered.lastIndexOf(',');
      for (final String tmpValue : tmpEntered.substring(0, Math.max(0, tmpSeparator)).split(",")) {
        tmpUsed.add(tmpValue.replace("\\\n", "").trim().toLowerCase(Locale.ROOT));
      }
      tmpEntered = tmpEntered.substring(tmpSeparator + 1);
    }
    // only the current line can be replaced
    tmpEntered = StringUtils.stripStart(tmpEntered.substring(tmpEntered.lastIndexOf('\n') + 1), null);
    return new Position(tmpProperty, tmpEntered, tmpUsed);
  }

  /**
   * The place inside the file the suggestions are requested for.
   */
  private static final class Position {
    private final ConfigProperty property;
    private final String entered;
    private final Set<String> used;

    /**
     * @param aProperty the property or null if this is the place for a name
     */
    private Position(final ConfigProperty aProperty, final String anEntered, final Set<String> aUsedValues) {
      property = aProperty;
      entered = anEntered;
      used = aUsedValues;
    }
  }
}
