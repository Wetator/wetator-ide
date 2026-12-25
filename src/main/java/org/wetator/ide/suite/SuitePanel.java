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


package org.wetator.ide.suite;

import java.awt.BorderLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;

import org.wetator.ide.language.WettParser;

/**
 * Edits a {@link TestSuite}.
 *
 * @author rbri
 */
public final class SuitePanel extends JPanel {

  private static final long serialVersionUID = 1L;

  private final JTable table;
  private final EntryTableModel tableModel;
  private final JLabel title;
  private final JButton runButton;
  private final transient Consumer<File> openAction;
  private transient TestSuite suite = new TestSuite();
  private File file;
  private File folder;
  private boolean dirty;

  /**
   * The constructor.
   *
   * @param aRunAction called to run the suite
   * @param anOpenAction called to open a test or a suite
   */
  public SuitePanel(final Runnable aRunAction, final Consumer<File> anOpenAction) {
    super(new BorderLayout());
    openAction = anOpenAction;

    title = new JLabel();
    title.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));

    tableModel = new EntryTableModel();
    table = new JTable(tableModel);
    table.setTableHeader(null);
    table.getColumnModel().getColumn(0).setMaxWidth(32);
    table.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(final MouseEvent anEvent) {
        final int tmpRow = table.rowAtPoint(anEvent.getPoint());
        if (anEvent.getClickCount() == 2 && tmpRow >= 0 && table.columnAtPoint(anEvent.getPoint()) > 0) {
          anOpenAction.accept(suite.getEntries().get(tmpRow).getFile());
        }
      }
    });

    final JToolBar tmpFileBar = createToolBar();
    addButton(tmpFileBar, "New", "Start with an empty suite", this::createNew);
    addButton(tmpFileBar, "Open...", "Open a suite", this::open);
    addButton(tmpFileBar, "Save", "Save the suite", this::save);
    runButton = addButton(tmpFileBar, "Run suite", "Run all the checked files together", aRunAction);

    final JToolBar tmpEditBar = createToolBar();
    addButton(tmpEditBar, "Add...", "Add files or all files of a folder", this::chooseFiles);
    addButton(tmpEditBar, "Remove", "Remove the selected files from the suite", this::removeSelected);
    addButton(tmpEditBar, "Up", "Move the selected file up", () -> move(-1));
    addButton(tmpEditBar, "Down", "Move the selected file down", () -> move(1));

    final JPanel tmpHeader = new JPanel(new BorderLayout());
    tmpHeader.add(tmpFileBar, BorderLayout.PAGE_START);
    tmpHeader.add(title, BorderLayout.CENTER);
    add(tmpHeader, BorderLayout.PAGE_START);
    add(new JScrollPane(table), BorderLayout.CENTER);
    add(tmpEditBar, BorderLayout.PAGE_END);
    updateTitle();
  }

  private static JToolBar createToolBar() {
    final JToolBar tmpToolBar = new JToolBar();
    tmpToolBar.setFloatable(false);
    return tmpToolBar;
  }

  private static JButton addButton(final JToolBar aToolBar, final String aText, final String aToolTip,
      final Runnable anAction) {
    final JButton tmpButton = new JButton(aText);
    tmpButton.setToolTipText(aToolTip);
    tmpButton.setFocusable(false);
    tmpButton.addActionListener(anEvent -> anAction.run());
    aToolBar.add(tmpButton);
    return tmpButton;
  }

  /**
   * Starts with an empty suite; use {@link #confirmUnsaved()} before.
   *
   * @param aFolder the folder used as start for the file dialogs
   */
  public void setFolder(final File aFolder) {
    folder = aFolder;
    setSuite(new TestSuite(), null);
  }

  /**
   * @param aRunnableFlag false to disable the run button
   */
  public void setRunnable(final boolean aRunnableFlag) {
    runButton.setEnabled(aRunnableFlag);
  }

  /**
   * @return the suite
   */
  public TestSuite getSuite() {
    return suite;
  }

  /**
   * @return the file or null if the suite was not saved so far
   */
  public File getFile() {
    return file;
  }

  /**
   * Asks the user if there are unsaved changes.
   *
   * @return false if the user canceled the current action
   */
  public boolean confirmUnsaved() {
    if (!dirty) {
      return true;
    }
    final int tmpAnswer = JOptionPane.showConfirmDialog(this, "Save the changes of the suite?", "Suite",
        JOptionPane.YES_NO_CANCEL_OPTION);
    if (tmpAnswer == JOptionPane.YES_OPTION) {
      save();
      return !dirty;
    }
    return tmpAnswer == JOptionPane.NO_OPTION;
  }

  private void createNew() {
    if (confirmUnsaved()) {
      setSuite(new TestSuite(), null);
    }
  }

  private void open() {
    final JFileChooser tmpChooser = createSuiteChooser();
    if (tmpChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
      // this ends up in open(File)
      openAction.accept(tmpChooser.getSelectedFile());
    }
  }

  /**
   * Opens a suite.
   *
   * @param aFile the file
   */
  public void open(final File aFile) {
    if (!confirmUnsaved()) {
      return;
    }
    try {
      setSuite(TestSuite.load(aFile), aFile);
    } catch (final IOException e) {
      showError("Can't read '" + aFile + "'.", e);
    }
  }

  private void setSuite(final TestSuite aSuite, final File aFile) {
    suite = aSuite;
    file = aFile;
    dirty = false;
    tableModel.fireTableDataChanged();
    updateTitle();
  }

  private void save() {
    File tmpFile = file;
    if (tmpFile == null) {
      final JFileChooser tmpChooser = createSuiteChooser();
      if (tmpChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
        return;
      }
      tmpFile = tmpChooser.getSelectedFile();
      if (!tmpFile.getName().toLowerCase(Locale.ROOT).endsWith(TestSuite.FILE_EXTENSION)) {
        tmpFile = new File(tmpFile.getParentFile(), tmpFile.getName() + TestSuite.FILE_EXTENSION);
      }
      if (tmpFile.exists() && JOptionPane.showConfirmDialog(this, "Replace '" + tmpFile.getName() + "'?", "Suite",
          JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
        return;
      }
    }
    try {
      suite.save(tmpFile);
      file = tmpFile;
      dirty = false;
      updateTitle();
    } catch (final IOException e) {
      showError("Can't write '" + tmpFile + "'.", e);
    }
  }

  private void chooseFiles() {
    final JFileChooser tmpChooser = new JFileChooser(folder);
    tmpChooser.setMultiSelectionEnabled(true);
    tmpChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
    tmpChooser.setFileFilter(new FileNameExtensionFilter("Wetator tests (*.wett)", "wett"));
    if (tmpChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
      addFiles(Arrays.asList(tmpChooser.getSelectedFiles()));
    }
  }

  /**
   * Adds the files to the suite. For a folder all the direct test files are added.
   *
   * @param aFiles the files and folders
   */
  public void addFiles(final List<File> aFiles) {
    boolean tmpAdded = false;
    for (final File tmpFile : aFiles) {
      if (tmpFile.isDirectory()) {
        final File[] tmpFiles = tmpFile.listFiles(aFile -> aFile.isFile() && isScript(aFile));
        if (tmpFiles != null) {
          Arrays.sort(tmpFiles);
          for (final File tmpChild : tmpFiles) {
            tmpAdded |= suite.add(tmpChild);
          }
        }
      } else if (isScript(tmpFile)) {
        tmpAdded |= suite.add(tmpFile);
      }
    }
    if (tmpAdded) {
      changed();
    }
  }

  private static boolean isScript(final File aFile) {
    return aFile.getName().toLowerCase(Locale.ROOT).endsWith(WettParser.FILE_EXTENSION);
  }

  private void removeSelected() {
    final int[] tmpRows = table.getSelectedRows();
    for (int i = tmpRows.length - 1; i >= 0; i--) {
      suite.remove(tmpRows[i]);
    }
    if (tmpRows.length > 0) {
      changed();
    }
  }

  private void move(final int anOffset) {
    final int tmpRow = table.getSelectedRow();
    final int tmpNewRow = tmpRow + anOffset;
    if (tmpRow >= 0 && tmpNewRow >= 0 && tmpNewRow < suite.getEntries().size()) {
      suite.move(tmpRow, tmpNewRow);
      changed();
      table.setRowSelectionInterval(tmpNewRow, tmpNewRow);
    }
  }

  private void changed() {
    dirty = true;
    tableModel.fireTableDataChanged();
    updateTitle();
  }

  private void updateTitle() {
    title.setText((dirty ? "*" : "") + (file == null ? "New suite" : file.getName()) + " ("
        + suite.getEnabledFiles().size() + " of " + suite.getEntries().size() + " files)");
  }

  private JFileChooser createSuiteChooser() {
    final JFileChooser tmpChooser = new JFileChooser(folder);
    tmpChooser.setFileFilter(new FileNameExtensionFilter("Wetator suites (*.wetsuite)", "wetsuite"));
    return tmpChooser;
  }

  private void showError(final String aMessage, final Exception anException) {
    JOptionPane.showMessageDialog(this, aMessage + "\n" + anException.getMessage(), "Suite", JOptionPane.ERROR_MESSAGE);
  }

  /**
   * The table model.
   */
  private final class EntryTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;

    @Override
    public int getRowCount() {
      return suite == null ? 0 : suite.getEntries().size();
    }

    @Override
    public int getColumnCount() {
      return 2;
    }

    @Override
    public Class<?> getColumnClass(final int aColumn) {
      return aColumn == 0 ? Boolean.class : String.class;
    }

    @Override
    public boolean isCellEditable(final int aRow, final int aColumn) {
      return aColumn == 0;
    }

    @Override
    public Object getValueAt(final int aRow, final int aColumn) {
      final TestSuite.Entry tmpEntry = suite.getEntries().get(aRow);
      if (aColumn == 0) {
        return tmpEntry.isEnabled();
      }
      final File tmpFile = tmpEntry.getFile();
      return tmpFile.isFile() ? tmpFile.getName() : tmpFile.getName() + " (missing)";
    }

    @Override
    public void setValueAt(final Object aValue, final int aRow, final int aColumn) {
      suite.getEntries().get(aRow).setEnabled((Boolean) aValue);
      dirty = true;
      updateTitle();
    }
  }
}
