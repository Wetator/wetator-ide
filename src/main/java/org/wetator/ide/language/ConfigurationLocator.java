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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

/**
 * Finds the wetator configuration to be used for a script.
 *
 * @author rbri
 */
public final class ConfigurationLocator {

  /** The default name of the configuration file. */
  public static final String CONFIG_FILE_NAME = "wetator.config";
  /** The extension of the configuration files. */
  public static final String CONFIG_FILE_EXTENSION = ".config";
  /** The extension of the variables files. */
  public static final String VARIABLES_FILE_EXTENSION = ".variables";

  private static final String VARIABLES_FILE_NAME = "wetator" + VARIABLES_FILE_EXTENSION;

  /**
   * Looks for the configuration in the directory of the file and in all the parents up to the root.
   *
   * @param aFile the script or suite
   * @param aRoot the last directory to look at; if null or not a parent of the file only the directory of the file is
   *        checked
   * @return the configuration file or null if nothing found
   */
  public static File find(final File aFile, final File aRoot) {
    final File tmpRoot = aRoot == null ? null : aRoot.getAbsoluteFile();
    File tmpDirectory = aFile.getAbsoluteFile().getParentFile();
    final boolean tmpInside = tmpRoot != null && tmpDirectory.toPath().startsWith(tmpRoot.toPath());

    while (tmpDirectory != null) {
      final File tmpConfig = new File(tmpDirectory, CONFIG_FILE_NAME);
      if (tmpConfig.isFile()) {
        return tmpConfig;
      }
      if (!tmpInside || tmpDirectory.equals(tmpRoot)) {
        return null;
      }
      tmpDirectory = tmpDirectory.getParentFile();
    }
    return null;
  }

  /**
   * @param aDirectory the directory
   * @return true if the directory contains a configuration
   */
  public static boolean isProject(final File aDirectory) {
    return new File(aDirectory, CONFIG_FILE_NAME).isFile();
  }

  /**
   * @param aDirectory the directory
   * @return the directory itself or the nearest parent with a configuration; null if there is none
   */
  public static File findProject(final File aDirectory) {
    File tmpDirectory = aDirectory.getAbsoluteFile();
    while (tmpDirectory != null && !isProject(tmpDirectory)) {
      tmpDirectory = tmpDirectory.getParentFile();
    }
    return tmpDirectory;
  }

  /**
   * @param aFile the file
   * @return true if this is a configuration or a variables file
   */
  public static boolean isConfiguration(final File aFile) {
    final String tmpName = aFile.getName().toLowerCase(Locale.ROOT);
    return tmpName.endsWith(CONFIG_FILE_EXTENSION) || tmpName.endsWith(VARIABLES_FILE_EXTENSION);
  }

  /**
   * @param aConfigFile the configuration file
   * @return the additional variables file; the engine reads the one from the current directory and the ide starts the
   *         engine in the directory of the configuration
   */
  public static File getVariablesFile(final File aConfigFile) {
    return new File(aConfigFile.getAbsoluteFile().getParentFile(), VARIABLES_FILE_NAME);
  }

  /**
   * Creates a minimal configuration file.
   *
   * @param aDirectory the directory; created if missing
   * @param aBaseUrl the base url
   * @return the new file
   * @throws IOException if the file can't be written or exists already
   */
  public static File create(final File aDirectory, final String aBaseUrl) throws IOException {
    final File tmpConfig = new File(aDirectory, CONFIG_FILE_NAME);
    Files.createDirectories(aDirectory.toPath());
    Files.write(tmpConfig.toPath(),
        List.of("wetator.baseUrl = " + aBaseUrl, "wetator.browser = Firefox_ESR", "wetator.outputDir = ./logs",
            "wetator.commandSets = org.wetator.commandset.IncubatorCommandSet"),
        StandardCharsets.ISO_8859_1, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    return tmpConfig;
  }

  /**
   * This class should not be instantiated.
   */
  private ConfigurationLocator() {
    // nothing
  }
}
