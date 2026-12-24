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

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class IdeVersionTest {

  @Test
  public void version() {
    // the placeholder is only replaced by maven
    Assert.assertFalse(IdeVersion.getVersion(), IdeVersion.getVersion().contains("$"));
    Assert.assertFalse(IdeVersion.getVersion().isEmpty());
  }

  @Test
  public void details() {
    final String tmpDetails = IdeVersion.getDetails(null);
    Assert.assertTrue(tmpDetails, tmpDetails.startsWith("Wetator IDE: "));
    Assert.assertTrue(tmpDetails, tmpDetails.contains("\nChromium: not available\n"));
    Assert.assertTrue(IdeVersion.getDetails("1.2").contains("\nChromium: 1.2\n"));
  }
}
