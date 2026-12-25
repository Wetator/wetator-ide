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
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.io.File;

import javax.swing.Icon;

import org.wetator.ide.language.ConfigurationLocator;
import org.wetator.ide.language.ProjectFiles;
import org.wetator.ide.runner.RunModel.Status;

/**
 * The icons of the application. They are painted; so they are sharp for all screen resolutions. All the coordinates are
 * based on a grid of 24 x 24.
 *
 * @author rbri
 */
public enum IdeIcon {
  /** Save. */
  SAVE,
  /** Save all. */
  SAVE_ALL,
  /** Run. */
  RUN,
  /** Run in step mode. */
  RUN_STEP,
  /** Run many files. */
  RUN_SELECTED,
  /** Execute the next command. */
  STEP,
  /** Continue. */
  RESUME,
  /** Pause. */
  PAUSE,
  /** Stop. */
  STOP,
  /** A folder. */
  FOLDER,
  /** A test. */
  SCRIPT,
  /** All the other files. */
  FILE,
  /** A configuration. */
  CONFIGURATION,
  /** Successful. */
  OK,
  /** Failed. */
  FAILED,
  /** Error. */
  ERROR,
  /** Ignored. */
  IGNORED,
  /** The next command. */
  WAITING,
  /** The page before a command. */
  PAGE_BEFORE,
  /** The page after a command. */
  PAGE_AFTER,
  /** A breakpoint. */
  BREAKPOINT;

  private static final int SMALL_SIZE = 16;
  private static final int LARGE_SIZE = 24;

  private static final Color OUTLINE = getColor("outline", 0x6E6E6E);
  private static final Color FILL = getColor("fill", 0xFFFFFF);
  private static final Color BLUE = getColor("blue", 0x1F87D6);
  private static final Color GREEN = getColor("green", 0x1FA32E);
  private static final Color RED = getColor("red", 0xD13B2F);
  private static final Color GOLD = getColor("gold", 0xE8A317);
  private static final Color GOLD_FILL = getColor("goldFill", 0xF9D58A);
  // the ones from the report
  private static final Color OK_COLOR = getColor("ok", 0xABCA50);
  private static final Color FAILED_COLOR = getColor("failed", 0x00749C);
  private static final Color ERROR_COLOR = getColor("error", 0xE65212);
  private static final Color DISABLED = getColor("disabled", 0xB9B9B9);

  private final Icon small = new SizedIcon(this, SMALL_SIZE);
  private final Icon large = new SizedIcon(this, LARGE_SIZE);

  private static Color getColor(final String aName, final int aDefault) {
    final Color tmpColor = EditorTheme.getColor("icon." + aName);
    return tmpColor == null ? new Color(aDefault) : tmpColor;
  }

  /**
   * @return the icon for trees, tables and menus
   */
  public Icon getSmall() {
    return small;
  }

  /**
   * @return the icon for the tool bar
   */
  public Icon getLarge() {
    return large;
  }

  /**
   * @param aStatus the status
   * @return the small icon or null if there is none for this status
   */
  public static Icon forStatus(final Status aStatus) {
    switch (aStatus) {
      case OK:
        return OK.small;
      case FAILED:
        return FAILED.small;
      case ERROR:
        return ERROR.small;
      case IGNORED:
        return IGNORED.small;
      case RUNNING:
      case WAITING:
        return WAITING.small;
      default:
        return null;
    }
  }

  /**
   * @param aFile the file
   * @return the icon for this type of file
   */
  public static IdeIcon forFile(final File aFile) {
    if (ConfigurationLocator.isConfiguration(aFile)) {
      return CONFIGURATION;
    }
    return ProjectFiles.isTest(aFile) ? SCRIPT : FILE;
  }

  private void paint(final Pen aPen) {
    switch (this) {
      case SAVE:
        aPen.paint(polygon(3, 3, 17, 3, 21, 7, 21, 21, 3, 21), GOLD_FILL, GOLD);
        aPen.paint(new Rectangle2D.Double(7, 13, 10, 8), FILL, GOLD);
        aPen.paint(new Rectangle2D.Double(8, 3, 7, 5), FILL, GOLD);
        break;
      case SAVE_ALL:
        disk(aPen, 7, 2);
        disk(aPen, 2, 7);
        break;
      case RUN:
        page(aPen, 2, 2);
        play(aPen, 11, 10);
        break;
      case RUN_STEP:
        page(aPen, 2, 2);
        play(aPen, 8, 10);
        aPen.fill(new Rectangle2D.Double(20, 10, 3, 12), GREEN);
        break;
      case RUN_SELECTED:
        page(aPen, 6, 1);
        page(aPen, 1, 5);
        play(aPen, 12, 11);
        break;
      case STEP:
        aPen.draw(new Arc2D.Double(4, 5, 14, 14, 15, 150, Arc2D.OPEN), BLUE, 2.4f);
        aPen.fill(polygon(13, 10, 22, 10, 17.5, 16), BLUE);
        aPen.fill(new Ellipse2D.Double(8.5, 15, 6, 6), OUTLINE);
        break;
      case RESUME:
        aPen.fill(new Rectangle2D.Double(3, 4, 4, 16), OUTLINE);
        aPen.fill(polygon(10, 4, 21, 12, 10, 20), BLUE);
        break;
      case PAUSE:
        aPen.fill(new Rectangle2D.Double(5, 4, 5, 16), BLUE);
        aPen.fill(new Rectangle2D.Double(14, 4, 5, 16), BLUE);
        break;
      case STOP:
        aPen.fill(new Rectangle2D.Double(4, 4, 16, 16), RED);
        break;
      case FOLDER:
        aPen.paint(polygon(2, 5, 9, 5, 11, 8, 22, 8, 22, 20, 2, 20), GOLD_FILL, GOLD);
        break;
      case SCRIPT:
        aPen.paint(sheet(4, 2, 16, 20), FILL, OUTLINE);
        lines(aPen, 7.5, BLUE, 8, 12.5, 17);
        break;
      case FILE:
        aPen.paint(sheet(4, 2, 16, 20), FILL, OUTLINE);
        break;
      case CONFIGURATION:
        for (int i = 0; i < 3; i++) {
          final double tmpY = 5.5 + i * 6.5;
          aPen.draw(new Line2D.Double(3, tmpY, 21, tmpY), OUTLINE, 1.6f);
          aPen.paint(new Ellipse2D.Double(i == 1 ? 13 : 5, tmpY - 2.5, 5, 5), FILL, BLUE);
        }
        break;
      case OK:
        aPen.drawRound(polyline(5, 12.5, 9.5, 17, 19, 7.5), OK_COLOR, 5f);
        break;
      case FAILED:
        cross(aPen, FAILED_COLOR);
        break;
      case ERROR:
        cross(aPen, ERROR_COLOR);
        break;
      case IGNORED:
        aPen.draw(new Line2D.Double(5, 12, 19, 12), OUTLINE, 2.6f);
        break;
      case WAITING:
        aPen.fill(polygon(6, 4, 20, 12, 6, 20), GOLD);
        break;
      case PAGE_BEFORE:
        aPen.paint(sheet(4, 2, 16, 20), FILL, OUTLINE);
        // the used control is marked
        aPen.draw(new Rectangle2D.Double(7.5, 8.5, 9, 4), ERROR_COLOR, 2f);
        lines(aPen, 7, OUTLINE, 16, 19);
        break;
      case PAGE_AFTER:
        aPen.paint(sheet(4, 2, 16, 20), FILL, OUTLINE);
        lines(aPen, 7.5, OUTLINE, 9.5, 13, 16.5);
        break;
      case BREAKPOINT:
        aPen.fill(new Ellipse2D.Double(4, 4, 16, 16), RED);
        break;
      default:
        break;
    }
  }

  private static void disk(final Pen aPen, final double anX, final double anY) {
    aPen.paint(polygon(anX, anY, anX + 11, anY, anX + 15, anY + 4, anX + 15, anY + 15, anX, anY + 15), GOLD_FILL, GOLD);
    aPen.paint(new Rectangle2D.Double(anX + 3.5, anY + 8.5, 8, 6.5), FILL, GOLD);
    aPen.paint(new Rectangle2D.Double(anX + 4, anY, 5, 4), FILL, GOLD);
  }

  private static void page(final Pen aPen, final double anX, final double anY) {
    aPen.paint(sheet(anX, anY, 14, 17), FILL, OUTLINE);
  }

  private static void play(final Pen aPen, final double anX, final double anY) {
    aPen.fill(polygon(anX, anY, anX + 11, anY + 6, anX, anY + 12), GREEN);
  }

  private static void cross(final Pen aPen, final Color aColor) {
    aPen.drawRound(new Line2D.Double(6.5, 6.5, 17.5, 17.5), aColor, 5f);
    aPen.drawRound(new Line2D.Double(17.5, 6.5, 6.5, 17.5), aColor, 5f);
  }

  private static void lines(final Pen aPen, final double anX, final Color aColor, final double... anYs) {
    for (final double tmpY : anYs) {
      aPen.draw(new Line2D.Double(anX, tmpY, anX + (anYs.length > 2 ? 9 : 7), tmpY), aColor, 1.8f);
    }
  }

  /**
   * A sheet of paper with a cut corner.
   */
  private static Shape sheet(final double anX, final double anY, final double aWidth, final double aHeight) {
    final double tmpCut = 4;
    return polygon(anX, anY, anX + aWidth - tmpCut, anY, anX + aWidth, anY + tmpCut, anX + aWidth, anY + aHeight, anX,
        anY + aHeight);
  }

  private static Path2D polyline(final double... aPoints) {
    final Path2D tmpPath = new Path2D.Double();
    tmpPath.moveTo(aPoints[0], aPoints[1]);
    for (int i = 2; i < aPoints.length; i += 2) {
      tmpPath.lineTo(aPoints[i], aPoints[i + 1]);
    }
    return tmpPath;
  }

  private static Path2D polygon(final double... aPoints) {
    final Path2D tmpPath = polyline(aPoints);
    tmpPath.closePath();
    return tmpPath;
  }

  /**
   * Handles the colors for disabled icons.
   */
  private static final class Pen {
    private final Graphics2D graphics;
    private final boolean enabled;

    private Pen(final Graphics2D aGraphics, final boolean anEnabledFlag) {
      graphics = aGraphics;
      enabled = anEnabledFlag;
    }

    private void fill(final Shape aShape, final Color aColor) {
      graphics.setColor(enabled ? aColor : DISABLED);
      graphics.fill(aShape);
    }

    private void draw(final Shape aShape, final Color aColor, final float aWidth) {
      draw(aShape, aColor, new BasicStroke(aWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
    }

    private void drawRound(final Shape aShape, final Color aColor, final float aWidth) {
      draw(aShape, aColor, new BasicStroke(aWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_MITER));
    }

    private void draw(final Shape aShape, final Color aColor, final BasicStroke aStroke) {
      graphics.setColor(enabled ? aColor : DISABLED);
      graphics.setStroke(aStroke);
      graphics.draw(aShape);
    }

    private void paint(final Shape aShape, final Color aFill, final Color anOutline) {
      graphics.setColor(enabled ? aFill : FILL);
      graphics.fill(aShape);
      draw(aShape, anOutline, 1.5f);
    }
  }

  /**
   * The icon in a given size.
   */
  private static final class SizedIcon implements Icon {
    private final IdeIcon icon;
    private final int size;

    private SizedIcon(final IdeIcon anIcon, final int aSize) {
      icon = anIcon;
      size = aSize;
    }

    @Override
    public int getIconWidth() {
      return size;
    }

    @Override
    public int getIconHeight() {
      return size;
    }

    @Override
    public void paintIcon(final Component aComponent, final Graphics aGraphics, final int anX, final int anY) {
      final Graphics2D tmpGraphics = (Graphics2D) aGraphics.create();
      try {
        tmpGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        tmpGraphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        tmpGraphics.translate(anX, anY);
        tmpGraphics.scale(size / 24d, size / 24d);
        icon.paint(new Pen(tmpGraphics, aComponent == null || aComponent.isEnabled()));
      } finally {
        tmpGraphics.dispose();
      }
    }
  }
}
