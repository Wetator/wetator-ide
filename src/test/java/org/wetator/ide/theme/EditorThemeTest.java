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


package org.wetator.ide.theme;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class EditorThemeTest {

  @Test
  public void boldHasTheSameWidth() {
    final Font tmpPlain = EditorTheme.getFont();
    final Font tmpBold = EditorTheme.createBold(tmpPlain);
    Assert.assertTrue(tmpBold.isBold());

    // the usual settings for the size of the text on windows
    for (final double tmpScale : new double[] { 1, 1.25, 1.5, 1.75, 2 }) {
      final FontRenderContext tmpContext = new FontRenderContext(
          AffineTransform.getScaleInstance(tmpScale, tmpScale), true, false);
      Assert.assertEquals("scale " + tmpScale, getWidth(tmpPlain, tmpContext), getWidth(tmpBold, tmpContext), 0.2);
    }
  }

  private static double getWidth(final Font aFont, final FontRenderContext aContext) {
    return aFont.getStringBounds("assert-content", aContext).getWidth();
  }
}
