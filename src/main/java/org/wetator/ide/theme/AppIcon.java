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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The icon of the application: the magnifying glass from the Wetator logo.<br>
 * It is painted for every size to be sharp everywhere.
 *
 * @author rbri
 */
public final class AppIcon {

  private static final int[] SIZES = { 16, 20, 24, 32, 40, 48, 64, 128, 256 };
  /** There is no space for all the stripes if the icon is smaller. */
  private static final int DETAIL_SIZE = 32;

  private static final Color ORANGE = new Color(0xE65212);
  private static final Color GREEN = new Color(0xABCA50);
  private static final Color BLUE = new Color(0x00749C);

  /**
   * @return the icon in all the sizes needed for the window and the task bar
   */
  public static List<Image> createImages() {
    final List<Image> tmpResult = new ArrayList<>();
    for (final int tmpSize : SIZES) {
      tmpResult.add(createImage(tmpSize));
    }
    return tmpResult;
  }

  /**
   * @param aSize the width and height
   * @return the icon
   */
  public static BufferedImage createImage(final int aSize) {
    final BufferedImage tmpImage = new BufferedImage(aSize, aSize, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D tmpGraphics = tmpImage.createGraphics();
    try {
      tmpGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      tmpGraphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      paint(tmpGraphics, aSize);
    } finally {
      tmpGraphics.dispose();
    }
    return tmpImage;
  }

  private static void paint(final Graphics2D aGraphics, final int aSize) {
    final double tmpCenterX = aSize * 0.61;
    final double tmpCenterY = aSize * 0.39;
    final double tmpRing = aSize * (aSize < DETAIL_SIZE ? 0.11 : 0.10);
    // the middle of the ring
    final double tmpRadius = aSize * 0.38 - tmpRing / 2;

    aGraphics.setColor(ORANGE);
    aGraphics.setStroke(new BasicStroke((float) (aSize * 0.15), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
    aGraphics.draw(new Line2D.Double(tmpCenterX - tmpRadius * 0.74, tmpCenterY + tmpRadius * 0.74, aSize * 0.07,
        aSize * 0.93));

    final Shape tmpLens = new Ellipse2D.Double(tmpCenterX - tmpRadius, tmpCenterY - tmpRadius, 2 * tmpRadius,
        2 * tmpRadius);
    aGraphics.setColor(Color.WHITE);
    aGraphics.fill(tmpLens);
    final Shape tmpClip = aGraphics.getClip();
    aGraphics.clip(tmpLens);
    final Color[] tmpColors = aSize < DETAIL_SIZE ? new Color[] { GREEN, GREEN, BLUE }
        : new Color[] { GREEN, GREEN, GREEN, GREEN, ORANGE, BLUE };
    final double tmpWidth = 2 * tmpRadius / tmpColors.length;
    for (int i = 0; i < tmpColors.length; i++) {
      aGraphics.setColor(tmpColors[i]);
      aGraphics.fill(new Rectangle2D.Double(tmpCenterX - tmpRadius + (i + 0.12) * tmpWidth, 0, tmpWidth * 0.76,
          aSize));
    }
    aGraphics.setClip(tmpClip);

    aGraphics.setColor(ORANGE);
    aGraphics.setStroke(new BasicStroke((float) tmpRing));
    aGraphics.draw(tmpLens);
  }

  /**
   * This class should not be instantiated.
   */
  private AppIcon() {
    // nothing
  }
}
