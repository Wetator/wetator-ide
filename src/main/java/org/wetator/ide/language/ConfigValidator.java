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

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.text.similarity.LevenshteinDistance;
import org.wetator.backend.IBrowser.BrowserType;
import org.wetator.core.WetatorConfiguration;
import org.wetator.ide.language.ConfigProperty.Type;
import org.wetator.util.StringUtil;

/**
 * Checks a configuration without starting the engine.<br>
 * An error is something the engine does not accept or that makes a test fail. A warning is something that is ignored by
 * the engine or that has a different effect than expected.
 *
 * @author rbri
 */
public final class ConfigValidator {

  private static final int MAX_DISTANCE = 2;

  private final File directory;
  private final boolean variablesOnly;

  /**
   * The constructor.
   *
   * @param aDirectory the directory of the configuration file; all the files are relative to this
   * @param aVariablesOnlyFlag true for a variables file
   */
  public ConfigValidator(final File aDirectory, final boolean aVariablesOnlyFlag) {
    directory = aDirectory;
    variablesOnly = aVariablesOnlyFlag;
  }

  /**
   * @param aText the content of the file
   * @return the list of problems
   */
  public List<WettProblem> validate(final String aText) {
    final List<WettProblem> tmpResult = new ArrayList<>();
    final Map<String, ConfigEntry> tmpEntries = new HashMap<>();
    for (final ConfigEntry tmpEntry : ConfigParser.parse(aText)) {
      if (tmpEntry.getInvalidEscape() != null) {
        addKeyProblem(tmpResult, tmpEntry, true, "The file can't be read because of the malformed text '"
            + tmpEntry.getInvalidEscape() + "'. Use / or \\\\ for a path.");
      }
      final ConfigEntry tmpPrevious = tmpEntries.put(tmpEntry.getKey(), tmpEntry);
      if (tmpPrevious != null) {
        addKeyProblem(tmpResult, tmpPrevious, false,
            "This value is not used because the property is defined again in line " + tmpEntry.getLine() + ".");
      }
    }

    final boolean tmpExtended = usesExtensions(tmpEntries);
    for (final ConfigEntry tmpEntry : tmpEntries.values()) {
      if (variablesOnly) {
        if (!tmpEntry.getKey().startsWith(WetatorConfiguration.VARIABLE_PREFIX)) {
          addKeyProblem(tmpResult, tmpEntry, false,
              "This is ignored. The names of the variables have to start with $ (or $$ for a secret).");
        }
      } else if (!tmpEntry.getKey().startsWith(WetatorConfiguration.VARIABLE_PREFIX)) {
        validate(tmpEntry, aText, tmpExtended, tmpResult);
      }
    }
    if (!variablesOnly) {
      validateDependencies(tmpEntries, tmpResult);
    }
    tmpResult.sort((aProblem1, aProblem2) -> Integer.compare(aProblem1.getStartOffset(), aProblem2.getStartOffset()));
    return tmpResult;
  }

  /**
   * The own command sets and scripters are able to use their own properties.
   */
  private static boolean usesExtensions(final Map<String, ConfigEntry> anEntries) {
    for (final String tmpName : new String[] { WetatorConfiguration.PROPERTY_COMMAND_SETS,
        WetatorConfiguration.PROPERTY_SCRIPTERS }) {
      final ConfigEntry tmpEntry = anEntries.get(tmpName);
      if (tmpEntry != null) {
        for (final String tmpClassName : split(tmpEntry)) {
          if (!tmpClassName.isBlank() && !tmpClassName.trim().startsWith("org.wetator.")) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private static List<String> split(final ConfigEntry anEntry) {
    // the same way the engine does it
    return StringUtil.extractStrings(anEntry.getValue(), ",", '\\');
  }

  private void validate(final ConfigEntry anEntry, final String aText, final boolean anExtendedFlag,
      final List<WettProblem> aResult) {
    if (anEntry.getKey().startsWith(WetatorConfiguration.PROPERTY_UPLOAD_MIME_TYPE)
        && ConfigProperty.find(anEntry.getKey()) == null) {
      addKeyProblem(aResult, anEntry, true, "The file extension is missing; e.g. '" + ConfigProperty.MIME_TYPE_PREFIX
          + "pdf'.");
      return;
    }

    final ConfigProperty tmpProperty = ConfigProperty.find(anEntry.getKey());
    if (tmpProperty == null) {
      final String tmpSimilar = findSimilar(anEntry.getKey());
      if (tmpSimilar != null) {
        addKeyProblem(aResult, anEntry, false,
            "Unknown property '" + anEntry.getKey() + "'. Did you mean '" + tmpSimilar + "'?");
      } else if (!anExtendedFlag) {
        addKeyProblem(aResult, anEntry, false, "Unknown property '" + anEntry.getKey() + "'.");
      }
      return;
    }

    final String tmpValue = anEntry.getValue();
    switch (tmpProperty.getType()) {
      case NUMBER:
        validateNumber(anEntry, tmpProperty, aResult);
        return;
      case BOOLEAN:
        if (!"true".equalsIgnoreCase(tmpValue) && !"false".equalsIgnoreCase(tmpValue)) {
          addValueProblem(aResult, anEntry, false, "Only 'true' and 'false' are supported (without blanks at the end);"
              + " everything else is the same as 'false'.");
        }
        return;
      case FLAG:
        if ("off".equalsIgnoreCase(tmpValue.trim()) || "false".equalsIgnoreCase(tmpValue.trim())) {
          addValueProblem(aResult, anEntry, false,
              "Any value enables this. Remove the property or the value to disable it.");
        }
        return;
      case BROWSERS:
        for (final String tmpBrowser : split(anEntry)) {
          if (!tmpBrowser.isBlank() && BrowserType.getForSymbol(tmpBrowser) == null) {
            addValueProblem(aResult, anEntry, false, "The browser '" + tmpBrowser.trim() + "' is unknown; it is ignored."
                + " Use " + String.join(", ", tmpProperty.getSuggestions()) + ".");
          }
        }
        return;
      case CLASS:
      case CLASSES:
        validateClasses(anEntry, tmpProperty, aResult);
        return;
      default:
        validateText(anEntry, tmpProperty, aText, aResult);
        return;
    }
  }

  private static void validateNumber(final ConfigEntry anEntry, final ConfigProperty aProperty,
      final List<WettProblem> aResult) {
    try {
      final int tmpNumber = Integer.parseInt(anEntry.getValue());
      if (tmpNumber < aProperty.getMinimum()) {
        addValueProblem(aResult, anEntry, true, "The value has to be at least " + aProperty.getMinimum() + ".");
      }
    } catch (final NumberFormatException e) {
      final String tmpHint = anEntry.getValue().trim().matches("[-+]?\\d+") ? " Remove the blanks at the end." : "";
      addValueProblem(aResult, anEntry, true, "The value is not a valid number." + tmpHint);
    }
  }

  private static void validateClasses(final ConfigEntry anEntry, final ConfigProperty aProperty,
      final List<WettProblem> aResult) {
    final List<String> tmpNames = new ArrayList<>();
    if (aProperty.isList()) {
      tmpNames.addAll(split(anEntry));
    } else {
      tmpNames.add(anEntry.getValue());
    }
    for (final String tmpName : tmpNames) {
      if (!tmpName.isBlank()) {
        try {
          Class.forName(tmpName.trim(), false, ConfigValidator.class.getClassLoader());
        } catch (final ClassNotFoundException | LinkageError e) {
          addValueProblem(aResult, anEntry, false,
              "The class '" + tmpName.trim() + "' is not part of the classpath of the ide.");
        }
      }
    }
  }

  private void validateText(final ConfigEntry anEntry, final ConfigProperty aProperty, final String aText,
      final List<WettProblem> aResult) {
    final Type tmpType = aProperty.getType();
    final String tmpValue = anEntry.getValue();
    final boolean tmpFiles = tmpType == Type.FILE || tmpType == Type.FILES;

    if (anEntry.getInvalidEscape() == null && (tmpFiles || tmpType == Type.DIRECTORY)) {
      // done by removing all the escaped ones
      final String tmpRaw = aText.substring(anEntry.getValueStart(), anEntry.getValueEnd()).replace("\\\\", "")
          .replace("\\\n", "").replace("\\:", "");
      if (tmpRaw.indexOf('\\') >= 0) {
        addValueProblem(aResult, anEntry, false, "A single backslash is removed from the path. Use / or \\\\ instead.");
        return;
      }
    }
    if (anEntry.getInvalidEscape() == null && tmpFiles) {
      final List<String> tmpNames = new ArrayList<>();
      if (tmpType == Type.FILES) {
        tmpNames.addAll(split(anEntry));
      } else {
        tmpNames.add(tmpValue);
      }
      for (final String tmpName : tmpNames) {
        if (!tmpName.isBlank() && !resolve(tmpName).isFile()) {
          addValueProblem(aResult, anEntry, true, "The file '" + tmpName + "' does not exist.");
        }
      }
    } else if (!tmpValue.equals(tmpValue.trim())) {
      addValueProblem(aResult, anEntry, false, "The blanks at the end are part of the value.");
    }
  }

  private File resolve(final String aName) {
    final File tmpFile = new File(aName);
    return tmpFile.isAbsolute() ? tmpFile : new File(directory, aName);
  }

  private static void validateDependencies(final Map<String, ConfigEntry> anEntries,
      final List<WettProblem> aResult) {
    final ConfigEntry tmpBaseUrl = anEntries.get(WetatorConfiguration.PROPERTY_BASE_URL);
    if (tmpBaseUrl == null) {
      aResult.add(new WettProblem("The required property '" + WetatorConfiguration.PROPERTY_BASE_URL + "' is missing.",
          true, 1, 0, 0));
    } else if (tmpBaseUrl.getValue().isEmpty()) {
      addKeyProblem(aResult, tmpBaseUrl, true, "The base url is required.");
    }

    final ConfigEntry tmpProxy = anEntries.get(WetatorConfiguration.PROPERTY_PROXY_HOST);
    if (tmpProxy != null && !tmpProxy.getValue().isEmpty()
        && !anEntries.containsKey(WetatorConfiguration.PROPERTY_PROXY_PORT)) {
      addKeyProblem(aResult, tmpProxy, true,
          "The property '" + WetatorConfiguration.PROPERTY_PROXY_PORT + "' is required also.");
    }

    final ConfigEntry tmpConnections = anEntries.get(ConfigProperty.DB_CONNECTIONS);
    if (tmpConnections != null) {
      for (final String tmpName : split(tmpConnections)) {
        for (final String tmpPart : new String[] { "driver", "url" }) {
          final String tmpKey = ConfigProperty.DB_PREFIX + tmpName.trim() + "." + tmpPart;
          if (!tmpName.isBlank() && !anEntries.containsKey(tmpKey)) {
            addValueProblem(aResult, tmpConnections, false, "The property '" + tmpKey + "' is missing.");
          }
        }
      }
    }
  }

  private static String findSimilar(final String aName) {
    final String tmpWithPrefix = WetatorConfiguration.PROPERTY_PREFIX + aName;
    for (final ConfigProperty tmpProperty : ConfigProperty.getProperties()) {
      final String tmpName = tmpProperty.getName();
      if (tmpName.equalsIgnoreCase(aName) || tmpName.equalsIgnoreCase(tmpWithPrefix)) {
        return tmpName;
      }
    }
    final LevenshteinDistance tmpDistance = new LevenshteinDistance(MAX_DISTANCE);
    String tmpResult = null;
    int tmpBest = Integer.MAX_VALUE;
    for (final ConfigProperty tmpProperty : ConfigProperty.getProperties()) {
      final int tmpCurrent = tmpDistance.apply(tmpProperty.getName(), aName);
      if (tmpCurrent >= 0 && tmpCurrent < tmpBest) {
        tmpBest = tmpCurrent;
        tmpResult = tmpProperty.getName();
      }
    }
    return tmpResult;
  }

  private static void addKeyProblem(final List<WettProblem> aResult, final ConfigEntry anEntry,
      final boolean anErrorFlag, final String aMessage) {
    aResult.add(new WettProblem(aMessage, anErrorFlag, anEntry.getLine(), anEntry.getKeyStart(), anEntry.getKeyEnd()));
  }

  private static void addValueProblem(final List<WettProblem> aResult, final ConfigEntry anEntry,
      final boolean anErrorFlag, final String aMessage) {
    if (anEntry.getValueStart() == anEntry.getValueEnd()) {
      addKeyProblem(aResult, anEntry, anErrorFlag, aMessage);
    } else {
      aResult.add(
          new WettProblem(aMessage, anErrorFlag, anEntry.getLine(), anEntry.getValueStart(), anEntry.getValueEnd()));
    }
  }
}
