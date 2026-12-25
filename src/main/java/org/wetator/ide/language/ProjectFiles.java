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
import java.nio.file.InvalidPathException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.wetator.core.WetatorConfiguration;

/**
 * Knows the files of a project that are important for the test author: the tests and the configurations. The output of
 * the test runs is not part of this.
 *
 * @author rbri
 */
public final class ProjectFiles {

  private static final String DEFAULT_OUTPUT_DIR = "./logs";
  /** Don't block the ui if there is a really large directory without tests. */
  private static final int MAX_DIRECTORIES = 2000;

  private final File root;

  /**
   * The constructor.
   *
   * @param aRoot the directory of the project
   */
  public ProjectFiles(final File aRoot) {
    root = aRoot.getAbsoluteFile();
  }

  /**
   * @param aFile the file
   * @return true if this is a test
   */
  public static boolean isTest(final File aFile) {
    return aFile.getName().toLowerCase(Locale.ROOT).endsWith(WettParser.FILE_EXTENSION);
  }

  /**
   * @param aConfigFile the configuration
   * @return the output directory as used by the engine or null if the configuration can't be read
   */
  public static File getOutputDirectory(final File aConfigFile) {
    String tmpValue = DEFAULT_OUTPUT_DIR;
    try {
      final String tmpText = new String(Files.readAllBytes(aConfigFile.toPath()), StandardCharsets.ISO_8859_1);
      for (final ConfigEntry tmpEntry : ConfigParser.parse(tmpText.replace("\r\n", "\n").replace('\r', '\n'))) {
        // the last one wins
        if (WetatorConfiguration.PROPERTY_OUTPUT_DIR.equals(tmpEntry.getKey())) {
          tmpValue = tmpEntry.getValue();
        }
      }
      final File tmpDirectory = new File(tmpValue);
      return normalize(
          tmpDirectory.isAbsolute() ? tmpDirectory : new File(aConfigFile.getAbsoluteFile().getParentFile(), tmpValue));
    } catch (final IOException | InvalidPathException e) {
      return null;
    }
  }

  private static File normalize(final File aFile) {
    return aFile.getAbsoluteFile().toPath().normalize().toFile();
  }

  /**
   * @param aDirectory a directory of the project
   * @return the tests, the configurations and all the directories with at least one of them
   */
  public List<File> list(final File aDirectory) {
    final Set<File> tmpOutput = getOutputDirectories(aDirectory);
    final List<File> tmpResult = new ArrayList<>();
    for (final File tmpFile : listSorted(aDirectory)) {
      if (tmpFile.isDirectory()) {
        if (isCandidate(tmpFile, tmpOutput) && containsFiles(tmpFile, tmpOutput, new int[] { MAX_DIRECTORIES })) {
          tmpResult.add(tmpFile);
        }
      } else if (isRelevant(tmpFile)) {
        tmpResult.add(tmpFile);
      }
    }
    return tmpResult;
  }

  /**
   * @param aFiles files and directories
   * @return all the tests; for a directory this includes the ones from the sub directories
   */
  public List<File> findTests(final Collection<File> aFiles) {
    final Set<File> tmpResult = new LinkedHashSet<>();
    for (final File tmpFile : aFiles) {
      if (tmpFile.isDirectory()) {
        collectTests(tmpFile, getOutputDirectories(tmpFile), tmpResult);
      } else if (isTest(tmpFile)) {
        tmpResult.add(tmpFile);
      }
    }
    return new ArrayList<>(tmpResult);
  }

  private static void collectTests(final File aDirectory, final Set<File> anOutput, final Set<File> aResult) {
    for (final File tmpFile : listSorted(aDirectory)) {
      if (tmpFile.isDirectory()) {
        if (isCandidate(tmpFile, anOutput)) {
          collectTests(tmpFile, withOutputDirectory(tmpFile, anOutput), aResult);
        }
      } else if (isTest(tmpFile)) {
        aResult.add(tmpFile);
      }
    }
  }

  /**
   * @param aDirectory the directory
   * @return the content; the directories are the first ones
   */
  public static List<File> listSorted(final File aDirectory) {
    final File[] tmpFiles = aDirectory.listFiles();
    if (tmpFiles == null) {
      return new ArrayList<>();
    }
    Arrays.sort(tmpFiles, (aFile1, aFile2) -> aFile1.isDirectory() == aFile2.isDirectory()
        ? aFile1.getName().compareToIgnoreCase(aFile2.getName()) : aFile1.isDirectory() ? -1 : 1);
    return Arrays.asList(tmpFiles);
  }

  private static boolean isRelevant(final File aFile) {
    return isTest(aFile) || ConfigurationLocator.isConfiguration(aFile);
  }

  private static boolean isCandidate(final File aDirectory, final Set<File> anOutput) {
    return !aDirectory.isHidden() && !aDirectory.getName().startsWith(".") && !anOutput.contains(normalize(aDirectory));
  }

  private static boolean containsFiles(final File aDirectory, final Set<File> anOutput, final int[] aBudget) {
    if (aBudget[0] <= 0) {
      // unknown; better show the directory
      return true;
    }
    aBudget[0]--;
    final List<File> tmpDirectories = new ArrayList<>();
    final File[] tmpFiles = aDirectory.listFiles();
    if (tmpFiles == null) {
      return false;
    }
    for (final File tmpFile : tmpFiles) {
      // the name is cheap; most of the files are already done
      if (isRelevant(tmpFile) && tmpFile.isFile()) {
        return true;
      }
      if (tmpFile.isDirectory()) {
        tmpDirectories.add(tmpFile);
      }
    }
    for (final File tmpDirectory : tmpDirectories) {
      if (isCandidate(tmpDirectory, anOutput) && containsFiles(tmpDirectory, anOutput, aBudget)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Every directory might have its own configuration.
   */
  private Set<File> getOutputDirectories(final File aDirectory) {
    Set<File> tmpResult = new HashSet<>();
    File tmpDirectory = aDirectory.getAbsoluteFile();
    while (tmpDirectory != null && tmpDirectory.toPath().startsWith(root.toPath())) {
      tmpResult = withOutputDirectory(tmpDirectory, tmpResult);
      tmpDirectory = tmpDirectory.getParentFile();
    }
    return tmpResult;
  }

  private static Set<File> withOutputDirectory(final File aDirectory, final Set<File> anOutput) {
    if (!ConfigurationLocator.isProject(aDirectory)) {
      return anOutput;
    }
    final File tmpOutput = getOutputDirectory(new File(aDirectory, ConfigurationLocator.CONFIG_FILE_NAME));
    if (tmpOutput == null) {
      return anOutput;
    }
    final Set<File> tmpResult = new HashSet<>(anOutput);
    tmpResult.add(tmpOutput);
    return tmpResult;
  }
}
