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

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Position;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rtextarea.RTextArea;
import org.wetator.ide.theme.EditorTheme;
import org.wetator.ide.theme.IdeIcon;

/**
 * The part of the ruler with the icons to show the page before and after a command. Invisible as long as there are no
 * pages.
 *
 * @author rbri
 */
final class PageRuler extends JComponent {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(PageRuler.class);
  private static final int CELL_WIDTH = 18;

  private final RTextArea textArea;
  /** The key is the line at the time of the run. */
  private final transient Map<Integer, Pages> pages = new TreeMap<>();
  private transient IPageListener listener;
  private transient Cell hoverCell;

  /**
   * The constructor.
   *
   * @param aTextArea the text component
   */
  PageRuler(final RTextArea aTextArea) {
    textArea = aTextArea;
    setVisible(false);
    ToolTipManager.sharedInstance().registerComponent(this);

    final MouseAdapter tmpMouseListener = new MouseAdapter() {
      @Override
      public void mouseMoved(final MouseEvent anEvent) {
        setHoverCell(findCell(anEvent));
      }

      @Override
      public void mouseExited(final MouseEvent anEvent) {
        setHoverCell(null);
      }

      @Override
      public void mouseClicked(final MouseEvent anEvent) {
        final Cell tmpCell = findCell(anEvent);
        if (tmpCell != null && listener != null && SwingUtilities.isLeftMouseButton(anEvent)) {
          listener.pageSelected(tmpCell.line, tmpCell.before);
        }
      }
    };
    addMouseListener(tmpMouseListener);
    addMouseMotionListener(tmpMouseListener);

    aTextArea.addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(final ComponentEvent anEvent) {
        revalidate();
      }
    });
    // the icons follow the text
    aTextArea.getDocument().addDocumentListener(new DocumentListener() {
      @Override
      public void insertUpdate(final DocumentEvent anEvent) {
        repaint();
      }

      @Override
      public void removeUpdate(final DocumentEvent anEvent) {
        repaint();
      }

      @Override
      public void changedUpdate(final DocumentEvent anEvent) {
        // nothing to do
      }
    });
  }

  /**
   * @param aListener informed about a click
   */
  void setListener(final IPageListener aListener) {
    listener = aListener;
  }

  /**
   * @param aLine the line (starting with 1)
   * @param aBeforeFlag true if there is a page before the command
   * @param anAfterFlag true if there is a page after the command
   */
  void setPages(final int aLine, final boolean aBeforeFlag, final boolean anAfterFlag) {
    if (!aBeforeFlag && !anAfterFlag) {
      return;
    }
    try {
      final Position tmpPosition = textArea.getDocument().createPosition(textArea.getLineStartOffset(aLine - 1));
      pages.put(aLine, new Pages(tmpPosition, aBeforeFlag, anAfterFlag));
      // stays visible to avoid jumping text at the start of the next run
      setVisible(true);
      repaint();
    } catch (final BadLocationException e) {
      LOG.debug("Can't mark line " + aLine, e);
    }
  }

  /**
   * Removes all icons.
   */
  void clear() {
    pages.clear();
    setHoverCell(null);
    repaint();
  }

  private void setHoverCell(final Cell aCell) {
    hoverCell = aCell;
    setCursor(aCell == null ? null : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    repaint();
  }

  private Cell findCell(final MouseEvent anEvent) {
    final boolean tmpBefore = anEvent.getX() < CELL_WIDTH;
    for (final Map.Entry<Integer, Pages> tmpEntry : pages.entrySet()) {
      final int tmpY = getY(tmpEntry.getValue());
      if (tmpY >= 0 && anEvent.getY() >= tmpY && anEvent.getY() < tmpY + textArea.getLineHeight()
          && (tmpBefore ? tmpEntry.getValue().before : tmpEntry.getValue().after)) {
        return new Cell(tmpEntry.getKey(), tmpBefore);
      }
    }
    return null;
  }

  private int getY(final Pages aPages) {
    try {
      return textArea.yForLineContaining(aPages.position.getOffset());
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the line.", e);
      return -1;
    }
  }

  @Override
  public String getToolTipText(final MouseEvent anEvent) {
    final Cell tmpCell = findCell(anEvent);
    if (tmpCell == null) {
      return null;
    }
    return tmpCell.before ? "Show the page before this command" : "Show the page after this command";
  }

  @Override
  public Dimension getPreferredSize() {
    return new Dimension(2 * CELL_WIDTH, textArea.getHeight());
  }

  @Override
  protected void paintComponent(final Graphics aGraphics) {
    aGraphics.setColor(getBackground());
    aGraphics.fillRect(0, 0, getWidth(), getHeight());
    for (final Map.Entry<Integer, Pages> tmpEntry : pages.entrySet()) {
      final int tmpY = getY(tmpEntry.getValue());
      if (tmpY < 0) {
        continue;
      }
      if (tmpEntry.getValue().before) {
        paintCell(aGraphics, IdeIcon.PAGE_BEFORE, tmpEntry.getKey(), true, tmpY);
      }
      if (tmpEntry.getValue().after) {
        paintCell(aGraphics, IdeIcon.PAGE_AFTER, tmpEntry.getKey(), false, tmpY);
      }
    }
  }

  private void paintCell(final Graphics aGraphics, final IdeIcon anIcon, final int aLine, final boolean aBeforeFlag,
      final int anY) {
    final int tmpX = aBeforeFlag ? 0 : CELL_WIDTH;
    if (hoverCell != null && hoverCell.line == aLine && hoverCell.before == aBeforeFlag) {
      final Color tmpColor = EditorTheme.getColor("editor.rulerHoverBackground");
      aGraphics.setColor(tmpColor == null ? Color.LIGHT_GRAY : tmpColor);
      aGraphics.fillRect(tmpX, anY, CELL_WIDTH, textArea.getLineHeight());
    }
    final Icon tmpIcon = anIcon.getSmall();
    tmpIcon.paintIcon(this, aGraphics, tmpX + (CELL_WIDTH - tmpIcon.getIconWidth()) / 2,
        anY + (textArea.getLineHeight() - tmpIcon.getIconHeight()) / 2);
  }

  /**
   * The available pages of a command.
   */
  private static final class Pages {
    private final Position position;
    private final boolean before;
    private final boolean after;

    private Pages(final Position aPosition, final boolean aBeforeFlag, final boolean anAfterFlag) {
      position = aPosition;
      before = aBeforeFlag;
      after = anAfterFlag;
    }
  }

  /**
   * One of the icons.
   */
  private static final class Cell {
    private final int line;
    private final boolean before;

    private Cell(final int aLine, final boolean aBeforeFlag) {
      line = aLine;
      before = aBeforeFlag;
    }
  }
}
