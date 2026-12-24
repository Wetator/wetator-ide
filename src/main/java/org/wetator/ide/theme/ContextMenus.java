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

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.JTextComponent;

/**
 * The context menus for the simple components; the editor has its own one.
 *
 * @author rbri
 */
public final class ContextMenus {

  /**
   * Adds a menu with the usual clipboard actions. For a read only component there is an action to clear the content
   * instead of the ones to change the text.
   *
   * @param aComponent the text component
   */
  public static void install(final JTextComponent aComponent) {
    final JPopupMenu tmpMenu = new JPopupMenu();
    final JMenuItem tmpCut = createItem("Cut", "ctrl X", aComponent::cut);
    final JMenuItem tmpCopy = createItem("Copy", "ctrl C", aComponent::copy);
    final JMenuItem tmpCopyAll = createItem("Copy all", null, () -> copy(aComponent.getText()));
    final JMenuItem tmpClear = createItem("Clear", null, () -> aComponent.setText(""));

    if (aComponent.isEditable()) {
      tmpMenu.add(tmpCut);
    }
    tmpMenu.add(tmpCopy);
    if (aComponent.isEditable()) {
      tmpMenu.add(createItem("Paste", "ctrl V", aComponent::paste));
    } else {
      tmpMenu.add(tmpCopyAll);
    }
    tmpMenu.addSeparator();
    tmpMenu.add(createItem("Select all", "ctrl A", () -> {
      aComponent.requestFocusInWindow();
      aComponent.selectAll();
    }));
    if (!aComponent.isEditable()) {
      tmpMenu.add(tmpClear);
    }

    beforeShow(tmpMenu, () -> {
      final boolean tmpSelection = aComponent.getSelectionStart() != aComponent.getSelectionEnd();
      final boolean tmpText = aComponent.getDocument().getLength() > 0;
      tmpCut.setEnabled(tmpSelection);
      tmpCopy.setEnabled(tmpSelection);
      tmpCopyAll.setEnabled(tmpText);
      tmpClear.setEnabled(tmpText);
    });
    aComponent.setComponentPopupMenu(tmpMenu);
  }

  /**
   * Adds a menu to copy the content of the table.
   *
   * @param aTable the table
   */
  public static void install(final JTable aTable) {
    final JPopupMenu tmpMenu = new JPopupMenu();
    final JMenuItem tmpCopy = createItem("Copy", "ctrl C", () -> copy(toText(aTable, aTable.getSelectedRows())));
    final JMenuItem tmpCopyAll = createItem("Copy all", null, () -> {
      final int[] tmpRows = new int[aTable.getRowCount()];
      for (int i = 0; i < tmpRows.length; i++) {
        tmpRows[i] = i;
      }
      copy(toText(aTable, tmpRows));
    });
    tmpMenu.add(tmpCopy);
    tmpMenu.add(tmpCopyAll);
    beforeShow(tmpMenu, () -> {
      tmpCopy.setEnabled(aTable.getSelectedRow() >= 0);
      tmpCopyAll.setEnabled(aTable.getRowCount() > 0);
    });
    aTable.setComponentPopupMenu(tmpMenu);

    // the menu should work for the row below the mouse
    aTable.addMouseListener(new MouseAdapter() {
      @Override
      public void mousePressed(final MouseEvent anEvent) {
        final int tmpRow = aTable.rowAtPoint(anEvent.getPoint());
        if (anEvent.getButton() == MouseEvent.BUTTON3 && tmpRow >= 0 && !aTable.isRowSelected(tmpRow)) {
          aTable.setRowSelectionInterval(tmpRow, tmpRow);
        }
      }
    });
  }

  /**
   * @param aTable the table
   * @param aRows the rows
   * @return one line for every row; the values are separated by tabs
   */
  static String toText(final JTable aTable, final int... aRows) {
    final StringBuilder tmpResult = new StringBuilder();
    for (final int tmpRow : aRows) {
      if (tmpResult.length() > 0) {
        tmpResult.append('\n');
      }
      for (int i = 0; i < aTable.getColumnCount(); i++) {
        final Object tmpValue = aTable.getValueAt(tmpRow, i);
        tmpResult.append(i == 0 ? "" : "\t").append(tmpValue == null ? "" : tmpValue);
      }
    }
    return tmpResult.toString();
  }

  private static JMenuItem createItem(final String aName, final String aKey, final Runnable anAction) {
    final JMenuItem tmpItem = new JMenuItem(aName);
    if (aKey != null) {
      // only to show the key; the components are supporting this already
      tmpItem.setAccelerator(KeyStroke.getKeyStroke(aKey));
    }
    tmpItem.addActionListener(anEvent -> anAction.run());
    return tmpItem;
  }

  private static void copy(final String aText) {
    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(aText), null);
  }

  private static void beforeShow(final JPopupMenu aMenu, final Runnable anAction) {
    aMenu.addPopupMenuListener(new PopupMenuListener() {
      @Override
      public void popupMenuWillBecomeVisible(final PopupMenuEvent anEvent) {
        anAction.run();
      }

      @Override
      public void popupMenuWillBecomeInvisible(final PopupMenuEvent anEvent) {
        // nothing to do
      }

      @Override
      public void popupMenuCanceled(final PopupMenuEvent anEvent) {
        // nothing to do
      }
    });
  }

  /**
   * This class should not be instantiated.
   */
  private ContextMenus() {
    // nothing
  }
}
