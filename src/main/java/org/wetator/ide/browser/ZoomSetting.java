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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * A zoom selected by the user; part of the preferences.
 *
 * @author rbri
 */
final class ZoomSetting {

  /** The supported values in percent. */
  static final List<Integer> PERCENTS = Collections.unmodifiableList(Arrays.asList(40, 50, 60, 75, 90, 100, 125, 150));

  /** Every level of Chromium is 20 percent larger than the previous one. */
  private static final double LEVEL_FACTOR = 1.2;

  private final Preferences preferences;
  private final String key;
  private final int defaultPercent;

  /**
   * The constructor.
   *
   * @param aPreferences the place to store the value
   * @param aName the name of the setting
   * @param aDefaultPercent the value used if the user has not selected one
   */
  ZoomSetting(final Preferences aPreferences, final String aName, final int aDefaultPercent) {
    preferences = aPreferences;
    key = "zoom." + aName;
    defaultPercent = aDefaultPercent;
  }

  /**
   * @return the zoom in percent
   */
  int getPercent() {
    final int tmpPercent = preferences.getInt(key, defaultPercent);
    return PERCENTS.contains(tmpPercent) ? tmpPercent : defaultPercent;
  }

  /**
   * @param aPercent the zoom in percent
   */
  void setPercent(final int aPercent) {
    preferences.putInt(key, aPercent);
  }

  /**
   * @return the zoom level for Chromium; 0 is the original size
   */
  double getLevel() {
    return Math.log(getPercent() / 100.0) / Math.log(LEVEL_FACTOR);
  }
}
