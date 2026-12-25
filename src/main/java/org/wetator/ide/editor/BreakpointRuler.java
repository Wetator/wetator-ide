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


package org.wetator.ide.editor;

import java.awt.AlphaComposite;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import javax.swing.Icon;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.Position;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rtextarea.RTextArea;
import org.wetator.ide.language.WettCommand;
import org.wetator.ide.language.WettParser;
import org.wetator.ide.theme.IdeIcon;

/**
 * The part of the ruler with the breakpoints. A click sets or removes a breakpoint; this is only possible for commands.
 *
 * @author rbri
 */
final class BreakpointRuler extends AbstractLineRuler {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(BreakpointRuler.class);
  private static final int WIDTH = 16;
  private static final float HOVER_ALPHA = 0.3f;

  private final transient List<Position> breakpoints = new ArrayList<>();
  private transient Runnable listener;
  /** The line of the command below the mouse or 0. */
  private int hoverLine;

  /**
   * The constructor.
   *
   * @param aTextArea the text component
   */
  BreakpointRuler(final RTextArea aTextArea) {
    super(aTextArea, WIDTH);

    final MouseAdapter tmpMouseListener = new MouseAdapter() {
      @Override
      public void mouseMoved(final MouseEvent anEvent) {
        setHoverLine(findCommandLine(anEvent));
      }

      @Override
      public void mouseExited(final MouseEvent anEvent) {
        setHoverLine(0);
      }

      @Override
      public void mousePressed(final MouseEvent anEvent) {
        if (SwingUtilities.isLeftMouseButton(anEvent)) {
          toggle(getLine(anEvent));
        }
      }
    };
    addMouseListener(tmpMouseListener);
    addMouseMotionListener(tmpMouseListener);
  }

  /**
   * @param aListener informed if the user has changed the breakpoints
   */
  void setListener(final Runnable aListener) {
    listener = aListener;
  }

  /**
   * Sets or removes the breakpoint.
   *
   * @param aLine one of the lines of the command (starting with 1)
   * @return false if there is no breakpoint and no command
   */
  boolean toggle(final int aLine) {
    final int tmpCommandLine = findCommandLine(aLine);
    // the command of a breakpoint might be a comment in the meantime
    final int tmpLine = tmpCommandLine == 0 ? aLine : tmpCommandLine;
    final boolean tmpRemoved = breakpoints.removeIf(aPosition -> getLine(aPosition) == tmpLine);
    if (!tmpRemoved) {
      if (tmpCommandLine == 0) {
        return false;
      }
      add(tmpLine);
    }
    repaint();
    if (listener != null) {
      listener.run();
    }
    return true;
  }

  /**
   * @return the lines (starting with 1)
   */
  SortedSet<Integer> getLines() {
    final SortedSet<Integer> tmpResult = new TreeSet<>();
    for (final Position tmpPosition : breakpoints) {
      tmpResult.add(getLine(tmpPosition));
    }
    return tmpResult;
  }

  /**
   * Replaces all the breakpoints; the listener is not informed.
   *
   * @param aLines the lines (starting with 1)
   */
  void setLines(final Collection<Integer> aLines) {
    breakpoints.clear();
    for (final int tmpLine : aLines) {
      if (tmpLine <= getTextArea().getLineCount()) {
        add(tmpLine);
      }
    }
    repaint();
  }

  private void add(final int aLine) {
    try {
      breakpoints.add(createPosition(aLine));
    } catch (final BadLocationException e) {
      LOG.debug("Can't mark line " + aLine, e);
    }
  }

  private int getLine(final Position aPosition) {
    try {
      return getTextArea().getLineOfOffset(aPosition.getOffset()) + 1;
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the line.", e);
      return 0;
    }
  }

  /**
   * @return the line below the mouse or 0
   */
  private int getLine(final MouseEvent anEvent) {
    try {
      final int tmpLine = getTextArea()
          .getLineOfOffset(getTextArea().viewToModel2D(new Point(0, anEvent.getY())));
      // the area below the last line
      return anEvent.getY() < getTextArea().yForLine(tmpLine) + getTextArea().getLineHeight() ? tmpLine + 1 : 0;
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the line.", e);
      return 0;
    }
  }

  private int findCommandLine(final MouseEvent anEvent) {
    return findCommandLine(getLine(anEvent));
  }

  /**
   * @return the line used by the engine for this command or 0 if there is no command at this line
   */
  private int findCommandLine(final int aLine) {
    for (final WettCommand tmpCommand : WettParser.parse(getTextArea().getText())) {
      if (!tmpCommand.isDisabled() && aLine >= tmpCommand.getFirstLine() && aLine <= tmpCommand.getLastLine()) {
        return tmpCommand.getLastLine();
      }
    }
    return 0;
  }

  private void setHoverLine(final int aLine) {
    if (aLine != hoverLine) {
      hoverLine = aLine;
      setCursor(aLine == 0 ? null : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      repaint();
    }
  }

  @Override
  public String getToolTipText(final MouseEvent anEvent) {
    if (getLines().contains(getLine(anEvent))) {
      return "Remove the breakpoint";
    }
    return findCommandLine(anEvent) == 0 ? null : "Set a breakpoint; the run waits before this command";
  }

  @Override
  protected void paintComponent(final Graphics aGraphics) {
    super.paintComponent(aGraphics);
    for (final Position tmpPosition : breakpoints) {
      paintIcon(aGraphics, getY(tmpPosition));
    }
    if (hoverLine > 0 && hoverLine <= getTextArea().getLineCount() && !getLines().contains(hoverLine)) {
      final Graphics2D tmpGraphics = (Graphics2D) aGraphics.create();
      try {
        tmpGraphics.setComposite(AlphaComposite.SrcOver.derive(HOVER_ALPHA));
        paintIcon(tmpGraphics, getTextArea().yForLine(hoverLine - 1));
      } catch (final BadLocationException e) {
        LOG.debug("Can't find line " + hoverLine, e);
      } finally {
        tmpGraphics.dispose();
      }
    }
  }

  private void paintIcon(final Graphics aGraphics, final int anY) {
    if (anY >= 0) {
      final Icon tmpIcon = IdeIcon.BREAKPOINT.getSmall();
      tmpIcon.paintIcon(this, aGraphics, (WIDTH - tmpIcon.getIconWidth()) / 2,
          anY + (getTextArea().getLineHeight() - tmpIcon.getIconHeight()) / 2);
    }
  }
}
