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


package org.wetator.ide.ui;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * The files or folders used before; the last one is the first entry. The list is part of the preferences.
 *
 * @author rbri
 */
public final class RecentFiles {

  private static final int MAX_SIZE = 10;

  private final Preferences preferences;
  private final String keyPrefix;

  /**
   * The constructor.
   *
   * @param aPreferences the place to store the list
   * @param aName the name of the list
   */
  public RecentFiles(final Preferences aPreferences, final String aName) {
    preferences = aPreferences;
    keyPrefix = "recent." + aName + ".";
  }

  /**
   * @return the entries; files that are missing at the moment are not part of the list
   */
  public List<File> getExisting() {
    final List<File> tmpResult = getAll();
    tmpResult.removeIf(aFile -> !aFile.exists());
    return Collections.unmodifiableList(tmpResult);
  }

  private List<File> getAll() {
    final List<File> tmpResult = new ArrayList<>();
    for (int i = 0; i < MAX_SIZE; i++) {
      final String tmpPath = preferences.get(keyPrefix + i, "");
      if (!tmpPath.isEmpty()) {
        tmpResult.add(new File(tmpPath));
      }
    }
    return tmpResult;
  }

  /**
   * Moves the file to the start of the list.
   *
   * @param aFile the file
   */
  public void add(final File aFile) {
    final File tmpFile = aFile.getAbsoluteFile();
    if (tmpFile.getPath().length() > Preferences.MAX_VALUE_LENGTH) {
      return;
    }
    final List<File> tmpFiles = getAll();
    tmpFiles.remove(tmpFile);
    tmpFiles.add(0, tmpFile);
    store(tmpFiles);
  }

  /**
   * Removes all entries.
   */
  public void clear() {
    store(Collections.emptyList());
  }

  private void store(final List<File> aFiles) {
    for (int i = 0; i < MAX_SIZE; i++) {
      if (i < aFiles.size()) {
        preferences.put(keyPrefix + i, aFiles.get(i).getPath());
      } else {
        preferences.remove(keyPrefix + i);
      }
    }
  }
}
