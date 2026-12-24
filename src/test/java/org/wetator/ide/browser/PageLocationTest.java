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

import java.io.File;

import org.junit.Assert;
import org.junit.Test;

/**
 * Tests for {@link PageLocation}.
 *
 * @author rbri
 */
public class PageLocationTest {

  @Test
  public void fromUrl() {
    final PageLocation tmpPage = new PageLocation(new File("a b/größe.html").getAbsoluteFile(), "highlight=%23id");
    Assert.assertEquals(tmpPage, PageLocation.fromUrl(tmpPage.toUrl()));
    // the notation used by chromium
    Assert.assertEquals(tmpPage, PageLocation.fromUrl(tmpPage.toUrl().replaceFirst("file:/+", "file:///") + "#top"));

    final PageLocation tmpReport = new PageLocation(new File("report.html").getAbsoluteFile(), "");
    Assert.assertEquals(tmpReport, PageLocation.fromUrl(tmpReport.toUrl() + "#top"));
  }

  @Test
  public void fromUrlNoFile() {
    Assert.assertNull(PageLocation.fromUrl("https://www.wetator.org/"));
    Assert.assertNull(PageLocation.fromUrl("about:blank"));
    Assert.assertNull(PageLocation.fromUrl("javascript:void(0)"));
    Assert.assertNull(PageLocation.fromUrl(""));
  }
}
