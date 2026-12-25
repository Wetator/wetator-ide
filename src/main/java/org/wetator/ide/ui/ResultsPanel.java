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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import org.wetator.ide.runner.RunModel;
import org.wetator.ide.runner.RunModel.Entry;
import org.wetator.ide.theme.ContextMenus;
import org.wetator.ide.theme.IdeIcon;

/**
 * Shows the results of a run as list.
 *
 * @author rbri
 */
public final class ResultsPanel extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final String NOTHING_EXECUTED = "Nothing executed so far.";
  private static final String[] COLUMNS = { "Status", "Line", "Command", "Message" };
  private static final int[] COLUMN_WIDTHS = { 90, 50, 420, 460 };
  private static final int INDENTATION = 16;

  private final transient Consumer<Entry> selectionListener;
  private final JTable table;
  private final EntryTableModel tableModel;
  private final JLabel summary;
  private final JButton showReportButton;
  private final JButton openReportButton;
  private transient RunModel model = new RunModel();
  private boolean updating;

  /**
   * The constructor.
   *
   * @param aSelectionListener informed if the user selects an entry
   * @param aShowReportAction called to show the report in the ide
   * @param anOpenReportAction called to open the report with the browser of the system
   */
  public ResultsPanel(final Consumer<Entry> aSelectionListener, final Runnable aShowReportAction,
      final Runnable anOpenReportAction) {
    super(new BorderLayout());
    selectionListener = aSelectionListener;
    tableModel = new EntryTableModel();
    table = new JTable(tableModel);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setDefaultRenderer(Object.class, new EntryRenderer());
    ContextMenus.install(table);
    for (int i = 0; i < COLUMN_WIDTHS.length; i++) {
      table.getColumnModel().getColumn(i).setPreferredWidth(COLUMN_WIDTHS[i]);
    }
    table.getSelectionModel().addListSelectionListener(anEvent -> {
      final int tmpRow = table.getSelectedRow();
      if (!updating && !anEvent.getValueIsAdjusting() && tmpRow >= 0) {
        aSelectionListener.accept(model.getEntries().get(tmpRow));
      }
    });

    // the preview might show something else (e.g. the report) in the meantime
    table.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(final MouseEvent anEvent) {
        final int tmpRow = table.rowAtPoint(anEvent.getPoint());
        if (SwingUtilities.isLeftMouseButton(anEvent) && tmpRow >= 0 && tmpRow == table.getSelectedRow()) {
          aSelectionListener.accept(model.getEntries().get(tmpRow));
        }
      }
    });

    summary = new JLabel(NOTHING_EXECUTED);
    showReportButton = new JButton("Show report");
    showReportButton.setToolTipText("Show the report of the last run in the preview");
    showReportButton.addActionListener(anEvent -> aShowReportAction.run());
    openReportButton = new JButton("Open report in browser");
    openReportButton.setToolTipText("Open the report of the last run with the default browser of the system");
    openReportButton.addActionListener(anEvent -> anOpenReportAction.run());
    setReportEnabled(false);
    final JPanel tmpButtons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
    tmpButtons.add(showReportButton);
    tmpButtons.add(openReportButton);

    final JPanel tmpHeader = new JPanel(new BorderLayout());
    tmpHeader.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
    tmpHeader.add(summary, BorderLayout.CENTER);
    tmpHeader.add(tmpButtons, BorderLayout.LINE_END);
    add(tmpHeader, BorderLayout.PAGE_START);
    add(new JScrollPane(table), BorderLayout.CENTER);
  }

  private void setReportEnabled(final boolean anEnabledFlag) {
    showReportButton.setEnabled(anEnabledFlag);
    openReportButton.setEnabled(anEnabledFlag);
  }

  /**
   * @param aModel the results of the new run
   */
  public void setModel(final RunModel aModel) {
    model = aModel;
    tableModel.fireTableDataChanged();
    setReportEnabled(false);
    summary.setText(NOTHING_EXECUTED);
  }

  /**
   * Updates the view after a change of the model.
   *
   * @param anEntry the changed entry
   */
  public void update(final Entry anEntry) {
    final int tmpNoOfRows = model.getEntries().size();
    if (tmpNoOfRows > tableModel.knownRows) {
      final int tmpFirst = tableModel.knownRows;
      tableModel.knownRows = tmpNoOfRows;
      tableModel.fireTableRowsInserted(tmpFirst, tmpNoOfRows - 1);
      follow(tmpNoOfRows - 1);
    }
    final int tmpRow = model.getEntries().lastIndexOf(anEntry);
    if (tmpRow >= 0) {
      tableModel.fireTableRowsUpdated(tmpRow, tmpRow);
    }
    summary.setText(model.getSummary());
  }

  /**
   * Informs about the start of a run.
   */
  public void started() {
    summary.setText("Running...");
  }

  /**
   * Selects an entry; same as a click from the user.
   *
   * @param anEntry the entry
   */
  public void select(final Entry anEntry) {
    final int tmpRow = model.getEntries().indexOf(anEntry);
    if (tmpRow < 0 || tmpRow >= table.getRowCount()) {
      return;
    }
    if (tmpRow == table.getSelectedRow()) {
      // there is no event if the selection is the same
      selectionListener.accept(anEntry);
    } else {
      table.setRowSelectionInterval(tmpRow, tmpRow);
    }
    table.scrollRectToVisible(table.getCellRect(tmpRow, 0, true));
  }

  private void follow(final int aRow) {
    updating = true;
    try {
      table.setRowSelectionInterval(aRow, aRow);
      table.scrollRectToVisible(table.getCellRect(aRow, 0, true));
    } finally {
      updating = false;
    }
  }

  /**
   * Shows the final state.
   */
  public void finished() {
    tableModel.knownRows = model.getEntries().size();
    tableModel.fireTableDataChanged();
    summary.setText((model.isSuccessful() ? "Success   " : "Failure   ") + model.getSummary());
    setReportEnabled(model.getReportFile() != null);

    // the first problem is the interesting one
    for (int i = 0; i < model.getEntries().size(); i++) {
      final Entry tmpEntry = model.getEntries().get(i);
      if (!tmpEntry.isGroup() && !tmpEntry.getMessage().isEmpty()) {
        table.setRowSelectionInterval(i, i);
        table.scrollRectToVisible(table.getCellRect(i, 0, true));
        break;
      }
    }
  }

  /**
   * The table model.
   */
  private final class EntryTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;

    private int knownRows;

    @Override
    public void fireTableDataChanged() {
      knownRows = model.getEntries().size();
      super.fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
      return knownRows;
    }

    @Override
    public int getColumnCount() {
      return COLUMNS.length;
    }

    @Override
    public String getColumnName(final int aColumn) {
      return COLUMNS[aColumn];
    }

    @Override
    public Object getValueAt(final int aRow, final int aColumn) {
      final Entry tmpEntry = model.getEntries().get(aRow);
      switch (aColumn) {
        case 0:
          return tmpEntry.getStatus().getLabel();
        case 1:
          return tmpEntry.getLine() == 0 ? "" : Integer.toString(tmpEntry.getLine());
        case 2:
          return tmpEntry.getText();
        default:
          return tmpEntry.getMessage();
      }
    }
  }

  /**
   * The renderer.
   */
  private final class EntryRenderer extends DefaultTableCellRenderer {
    private static final long serialVersionUID = 1L;

    @Override
    public Component getTableCellRendererComponent(final JTable aTable, final Object aValue, final boolean aSelected,
        final boolean aFocus, final int aRow, final int aColumn) {
      super.getTableCellRendererComponent(aTable, aValue, aSelected, false, aRow, aColumn);
      final Entry tmpEntry = model.getEntries().get(aRow);
      setIcon(aColumn == 0 ? IdeIcon.forStatus(tmpEntry.getStatus()) : null);
      setFont(aTable.getFont().deriveFont(tmpEntry.isGroup() ? Font.BOLD : Font.PLAIN));
      setToolTipText(aColumn == COLUMNS.length - 1 && !tmpEntry.getMessage().isEmpty() ? tmpEntry.getMessage() : null);
      final int tmpIndentation = aColumn == 2 ? tmpEntry.getDepth() * INDENTATION : 0;
      setBorder(BorderFactory.createEmptyBorder(0, 4 + tmpIndentation, 0, 4));
      return this;
    }
  }
}
