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


package org.wetator.ide.browser;

import java.util.prefs.Preferences;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class ZoomSettingTest {

  private final Preferences preferences = Preferences.userRoot().node("org/wetator/ide/test" + System.nanoTime());

  @After
  public void tearDown() throws Exception {
    preferences.removeNode();
  }

  @Test
  public void store() {
    final ZoomSetting tmpZoom = new ZoomSetting(preferences, "page", 60);
    Assert.assertEquals(60, tmpZoom.getPercent());

    tmpZoom.setPercent(75);
    Assert.assertEquals(75, new ZoomSetting(preferences, "page", 60).getPercent());
    Assert.assertEquals(100, new ZoomSetting(preferences, "report", 100).getPercent());
  }

  @Test
  public void unsupportedValue() {
    preferences.put("zoom.page", "7");
    Assert.assertEquals(60, new ZoomSetting(preferences, "page", 60).getPercent());
    preferences.put("zoom.page", "abc");
    Assert.assertEquals(60, new ZoomSetting(preferences, "page", 60).getPercent());
  }

  @Test
  public void level() {
    Assert.assertEquals(0, new ZoomSetting(preferences, "page", 100).getLevel(), 0.0001);
    for (final int tmpPercent : ZoomSetting.PERCENTS) {
      final double tmpLevel = new ZoomSetting(preferences, "page", tmpPercent).getLevel();
      Assert.assertEquals(tmpPercent / 100.0, Math.pow(1.2, tmpLevel), 0.0001);
    }
  }
}
