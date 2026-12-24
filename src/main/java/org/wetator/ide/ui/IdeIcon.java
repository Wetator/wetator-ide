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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.Icon;

import org.wetator.ide.runner.RunModel.Status;

/**
 * The icons; painted to be sharp for all screen resolutions.
 *
 * @author rbri
 */
public enum IdeIcon implements Icon {
  /** Run. */
  RUN(new Color(0x2E8B45)),
  /** Run a suite. */
  RUN_ALL(new Color(0x2E8B45)),
  /** Run in step mode. */
  RUN_STEP(new Color(0x2E8B45)),
  /** Execute the next command. */
  STEP(new Color(0x2F6FB5)),
  /** Continue. */
  RESUME(new Color(0x2F6FB5)),
  /** Pause. */
  PAUSE(new Color(0x2F6FB5)),
  /** Stop. */
  STOP(new Color(0xC23B32)),
  /** Successful. */
  OK(new Color(0x2E8B45)),
  /** Failed. */
  FAILED(new Color(0xD9822B)),
  /** Error. */
  ERROR(new Color(0xC23B32)),
  /** Ignored. */
  IGNORED(new Color(0x9A9A9A)),
  /** The next command. */
  WAITING(new Color(0xD9A400));

  private static final int SIZE = 16;
  private static final Color DISABLED_COLOR = new Color(0xB8B8B8);

  private final Color color;

  IdeIcon(final Color aColor) {
    color = aColor;
  }

  /**
   * @param aStatus the status
   * @return the icon or null if there is none for this status
   */
  public static IdeIcon forStatus(final Status aStatus) {
    switch (aStatus) {
      case OK:
        return OK;
      case FAILED:
        return FAILED;
      case ERROR:
        return ERROR;
      case IGNORED:
        return IGNORED;
      case RUNNING:
      case WAITING:
        return WAITING;
      default:
        return null;
    }
  }

  @Override
  public int getIconWidth() {
    return SIZE;
  }

  @Override
  public int getIconHeight() {
    return SIZE;
  }

  @Override
  public void paintIcon(final Component aComponent, final Graphics aGraphics, final int anX, final int anY) {
    final Graphics2D tmpGraphics = (Graphics2D) aGraphics.create();
    try {
      tmpGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      tmpGraphics.translate(anX, anY);
      tmpGraphics.setColor(aComponent == null || aComponent.isEnabled() ? color : DISABLED_COLOR);
      tmpGraphics.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      paint(tmpGraphics);
    } finally {
      tmpGraphics.dispose();
    }
  }

  private void paint(final Graphics2D aGraphics) {
    switch (this) {
      case RUN:
        triangle(aGraphics, 4, 13);
        break;
      case RUN_ALL:
        triangle(aGraphics, 1, 8);
        triangle(aGraphics, 8, 15);
        break;
      case RUN_STEP:
        triangle(aGraphics, 2, 10);
        aGraphics.fillOval(11, 6, 4, 4);
        break;
      case RESUME:
        aGraphics.fillRect(2, 3, 3, 10);
        triangle(aGraphics, 7, 14);
        break;
      case STEP:
        aGraphics.drawArc(3, 3, 10, 10, 0, 180);
        final Path2D tmpPath = new Path2D.Double();
        tmpPath.moveTo(9.5, 8);
        tmpPath.lineTo(16, 8);
        tmpPath.lineTo(12.8, 12);
        tmpPath.closePath();
        aGraphics.fill(tmpPath);
        aGraphics.fillOval(6, 10, 4, 4);
        break;
      case PAUSE:
        aGraphics.fillRect(4, 3, 3, 10);
        aGraphics.fillRect(9, 3, 3, 10);
        break;
      case STOP:
        aGraphics.fillRect(3, 3, 10, 10);
        break;
      case OK:
        aGraphics.drawLine(3, 8, 6, 12);
        aGraphics.drawLine(6, 12, 13, 4);
        break;
      case ERROR:
      case FAILED:
        aGraphics.drawLine(4, 4, 12, 12);
        aGraphics.drawLine(12, 4, 4, 12);
        break;
      case IGNORED:
        aGraphics.drawLine(4, 8, 12, 8);
        break;
      case WAITING:
        triangle(aGraphics, 4, 13);
        break;
      default:
        break;
    }
  }

  private static void triangle(final Graphics2D aGraphics, final int aLeft, final int aRight) {
    aGraphics.fillPolygon(new int[] { aLeft, aRight, aLeft }, new int[] { 3, 8, 13 }, 3);
  }
}
