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


package org.wetator.ide.suite;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A list of test files to be executed together.<br>
 * The file format is plain text: one test file per line, relative to the directory of the suite. Lines starting with #
 * are comments, a file starting with ! is part of the suite but disabled.
 *
 * @author rbri
 */
public final class TestSuite {

  /** The file extension. */
  public static final String FILE_EXTENSION = ".wetsuite";

  private static final String COMMENT = "#";
  private static final String DISABLED = "!";

  private final List<Entry> entries = new ArrayList<>();
  private final List<String> header = new ArrayList<>();

  /**
   * @param aFile the suite file
   * @return the suite
   * @throws IOException if the file can't be read
   */
  public static TestSuite load(final File aFile) throws IOException {
    final TestSuite tmpSuite = new TestSuite();
    final Path tmpDirectory = aFile.getAbsoluteFile().toPath().getParent();
    for (final String tmpLine : Files.readAllLines(aFile.toPath(), StandardCharsets.UTF_8)) {
      String tmpName = tmpLine.trim();
      if (tmpName.startsWith(COMMENT)) {
        tmpSuite.header.add(tmpName);
      } else if (!tmpName.isEmpty()) {
        final boolean tmpEnabled = !tmpName.startsWith(DISABLED);
        if (!tmpEnabled) {
          tmpName = tmpName.substring(DISABLED.length()).trim();
        }
        tmpSuite.entries.add(new Entry(tmpDirectory.resolve(tmpName).normalize().toFile(), tmpEnabled));
      }
    }
    return tmpSuite;
  }

  /**
   * Writes the suite. All comments are moved to the start of the file.
   *
   * @param aFile the suite file
   * @throws IOException if the file can't be written
   */
  public void save(final File aFile) throws IOException {
    final Path tmpDirectory = aFile.getAbsoluteFile().toPath().getParent();
    final List<String> tmpLines = new ArrayList<>(header);
    for (final Entry tmpEntry : entries) {
      final Path tmpPath = tmpEntry.getFile().getAbsoluteFile().toPath().normalize();
      String tmpName;
      try {
        tmpName = tmpDirectory.normalize().relativize(tmpPath).toString();
      } catch (final IllegalArgumentException e) {
        // e.g. a different drive
        tmpName = tmpPath.toString();
      }
      tmpLines.add((tmpEntry.isEnabled() ? "" : DISABLED) + tmpName.replace(File.separatorChar, '/'));
    }
    Files.write(aFile.toPath(), tmpLines, StandardCharsets.UTF_8);
  }

  /**
   * @return the entries; the list is not modifiable
   */
  public List<Entry> getEntries() {
    return Collections.unmodifiableList(entries);
  }

  /**
   * @return the enabled files
   */
  public List<File> getEnabledFiles() {
    final List<File> tmpResult = new ArrayList<>();
    for (final Entry tmpEntry : entries) {
      if (tmpEntry.isEnabled()) {
        tmpResult.add(tmpEntry.getFile());
      }
    }
    return tmpResult;
  }

  /**
   * Adds a file to the end; does nothing if the file is already part of the suite.
   *
   * @param aFile the file
   * @return true if the file was added
   */
  public boolean add(final File aFile) {
    for (final Entry tmpEntry : entries) {
      if (tmpEntry.getFile().equals(aFile)) {
        return false;
      }
    }
    entries.add(new Entry(aFile, true));
    return true;
  }

  /**
   * @param anIndex the index of the entry to remove
   */
  public void remove(final int anIndex) {
    entries.remove(anIndex);
  }

  /**
   * @param anIndex the index of the entry to move
   * @param aNewIndex the new index
   */
  public void move(final int anIndex, final int aNewIndex) {
    entries.add(aNewIndex, entries.remove(anIndex));
  }

  /**
   * One file of the suite.
   */
  public static final class Entry {
    private final File file;
    private boolean enabled;

    /**
     * The constructor.
     *
     * @param aFile the file
     * @param anEnabledFlag true if the file should be executed
     */
    public Entry(final File aFile, final boolean anEnabledFlag) {
      file = aFile;
      enabled = anEnabledFlag;
    }

    /**
     * @return the file
     */
    public File getFile() {
      return file;
    }

    /**
     * @return true if the file should be executed
     */
    public boolean isEnabled() {
      return enabled;
    }

    /**
     * @param anEnabledFlag true if the file should be executed
     */
    public void setEnabled(final boolean anEnabledFlag) {
      enabled = anEnabledFlag;
    }
  }
}
