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
import java.util.List;

/**
 * Finds the wetator configuration to be used for a script.
 *
 * @author rbri
 */
public final class ConfigurationLocator {

  /** The default name of the configuration file. */
  public static final String CONFIG_FILE_NAME = "wetator.config";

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
   * Creates a minimal configuration file.
   *
   * @param aDirectory the directory
   * @param aBaseUrl the base url
   * @return the new file
   * @throws IOException if the file can't be written
   */
  public static File create(final File aDirectory, final String aBaseUrl) throws IOException {
    final File tmpConfig = new File(aDirectory, CONFIG_FILE_NAME);
    Files.write(tmpConfig.toPath(),
        List.of("wetator.baseUrl = " + aBaseUrl, "wetator.browser = Firefox_ESR", "wetator.outputDir = ./logs",
            "wetator.commandSets = org.wetator.commandset.IncubatorCommandSet"),
        StandardCharsets.ISO_8859_1);
    return tmpConfig;
  }

  /**
   * This class should not be instantiated.
   */
  private ConfigurationLocator() {
    // nothing
  }
}
