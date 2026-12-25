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

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Position;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rtextarea.RTextArea;

/**
 * Base for the additional parts of the ruler. The marks follow the text.
 *
 * @author rbri
 */
abstract class AbstractLineRuler extends JComponent {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(AbstractLineRuler.class);

  private final RTextArea textArea;
  private final int width;

  /**
   * The constructor.
   *
   * @param aTextArea the text component
   * @param aWidth the width of the ruler
   */
  AbstractLineRuler(final RTextArea aTextArea, final int aWidth) {
    textArea = aTextArea;
    width = aWidth;
    ToolTipManager.sharedInstance().registerComponent(this);

    aTextArea.addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(final ComponentEvent anEvent) {
        revalidate();
      }
    });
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
   * @return the text component
   */
  protected RTextArea getTextArea() {
    return textArea;
  }

  /**
   * @param aLine the line (starting with 1)
   * @return the position
   * @throws BadLocationException if there is no such line
   */
  protected Position createPosition(final int aLine) throws BadLocationException {
    int tmpOffset = textArea.getLineStartOffset(aLine - 1);
    // the start of the document is a special case; this position never moves
    if (tmpOffset == 0 && textArea.getLineEndOffset(0) > 1) {
      tmpOffset = 1;
    }
    return textArea.getDocument().createPosition(tmpOffset);
  }

  /**
   * @param aPosition the position
   * @return the start of the line in pixel or -1
   */
  protected int getY(final Position aPosition) {
    try {
      return textArea.yForLineContaining(aPosition.getOffset());
    } catch (final BadLocationException e) {
      LOG.debug("Can't find the line.", e);
      return -1;
    }
  }

  @Override
  public Dimension getPreferredSize() {
    return new Dimension(width, textArea.getHeight());
  }

  @Override
  protected void paintComponent(final Graphics aGraphics) {
    aGraphics.setColor(getBackground());
    aGraphics.fillRect(0, 0, getWidth(), getHeight());
  }
}
