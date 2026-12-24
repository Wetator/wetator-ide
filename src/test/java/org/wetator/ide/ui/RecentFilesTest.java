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
import java.util.Arrays;
import java.util.prefs.Preferences;

import org.junit.After;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class RecentFilesTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private final Preferences preferences = Preferences.userRoot().node("org/wetator/ide/test" + System.nanoTime());
  private final RecentFiles recentFiles = new RecentFiles(preferences, "file");

  @After
  public void tearDown() throws Exception {
    preferences.removeNode();
  }

  @Test
  public void order() throws Exception {
    final File tmpFirst = folder.newFile("a");
    final File tmpSecond = folder.newFile("b");
    recentFiles.add(tmpFirst);
    recentFiles.add(tmpSecond);
    Assert.assertEquals(Arrays.asList(tmpSecond, tmpFirst), recentFiles.getExisting());
    recentFiles.add(tmpFirst);
    Assert.assertEquals(Arrays.asList(tmpFirst, tmpSecond), recentFiles.getExisting());

    // the lists are independent
    Assert.assertTrue(new RecentFiles(preferences, "folder").getExisting().isEmpty());
    recentFiles.clear();
    Assert.assertTrue(recentFiles.getExisting().isEmpty());
  }

  @Test
  public void limitAndMissing() throws Exception {
    for (int i = 0; i < 12; i++) {
      recentFiles.add(folder.newFile("f" + i));
    }
    Assert.assertEquals(10, recentFiles.getExisting().size());
    Assert.assertEquals("f11", recentFiles.getExisting().get(0).getName());

    Assert.assertTrue(new File(folder.getRoot(), "f11").delete());
    Assert.assertEquals("f10", recentFiles.getExisting().get(0).getName());
  }
}
