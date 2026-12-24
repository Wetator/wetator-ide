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


package org.wetator.ide.git;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.text.BadLocationException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.wetator.ide.git.GitChange.Kind;
import org.wetator.ide.theme.ContextMenus;
import org.wetator.ide.theme.EditorTheme;

/**
 * The view of the changes together with the git actions.
 *
 * @author rbri
 */
public final class GitPanel extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(GitPanel.class);

  private static final String TITLE = "Git";

  // one git command at a time
  private final transient ExecutorService executor = Executors.newSingleThreadExecutor(aRunnable -> {
    final Thread tmpThread = new Thread(aRunnable, "wetator-ide git commands");
    tmpThread.setDaemon(true);
    return tmpThread;
  });

  private final transient BooleanSupplier saveAction;
  private final transient Runnable filesChangedAction;
  private final transient Consumer<String> console;

  private final JLabel branchLabel = new JLabel();
  private final JTextArea messageArea = new JTextArea(3, 30);
  private final ChangeTableModel tableModel = new ChangeTableModel();
  private final JTable table = new JTable(tableModel);
  private final RSyntaxTextArea diffArea = new RSyntaxTextArea();
  private final transient List<JButton> actionButtons = new ArrayList<>();
  private final JButton refreshButton;

  private File folder;
  private transient GitClient client;
  private transient GitStatus status;

  /**
   * The constructor.
   *
   * @param aSaveAction called before a git action to save all open files; returns false to cancel
   * @param aFilesChangedAction called if git might have changed the files
   * @param aConsole receives the output of git
   */
  public GitPanel(final BooleanSupplier aSaveAction, final Runnable aFilesChangedAction,
      final Consumer<String> aConsole) {
    super(new BorderLayout());
    saveAction = aSaveAction;
    filesChangedAction = aFilesChangedAction;
    console = aConsole;

    final JPanel tmpHeader = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
    refreshButton = new JButton("Refresh");
    refreshButton.addActionListener(anEvent -> refresh());
    tmpHeader.add(refreshButton);
    addAction(tmpHeader, "Pull", "Get the changes from the remote repository", this::pull);
    addAction(tmpHeader, "Push", "Send all commits to the remote repository", this::push);
    tmpHeader.add(branchLabel);
    add(tmpHeader, BorderLayout.PAGE_START);

    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getColumnModel().getColumn(0).setMaxWidth(32);
    table.getColumnModel().getColumn(1).setPreferredWidth(80);
    table.getColumnModel().getColumn(1).setMaxWidth(110);
    table.getSelectionModel().addListSelectionListener(anEvent -> {
      if (!anEvent.getValueIsAdjusting()) {
        showDiff();
      }
    });

    messageArea.setLineWrap(true);
    messageArea.setWrapStyleWord(true);
    ContextMenus.install(messageArea);
    final JPanel tmpCommitButtons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
    addAction(tmpCommitButtons, "Commit", "Commit the checked files", () -> commit(false));
    addAction(tmpCommitButtons, "Commit and push", "Commit the checked files and push", () -> commit(true));
    final JPanel tmpCommit = new JPanel(new BorderLayout(0, 4));
    tmpCommit.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
    tmpCommit.add(new JLabel("Commit message"), BorderLayout.PAGE_START);
    tmpCommit.add(new JScrollPane(messageArea), BorderLayout.CENTER);
    tmpCommit.add(tmpCommitButtons, BorderLayout.PAGE_END);

    final JPanel tmpChanges = new JPanel(new BorderLayout());
    tmpChanges.add(new JScrollPane(table), BorderLayout.CENTER);
    tmpChanges.add(tmpCommit, BorderLayout.PAGE_END);

    diffArea.setEditable(false);
    diffArea.setHighlightCurrentLine(false);
    final RTextScrollPane tmpDiff = new RTextScrollPane(diffArea, false);
    EditorTheme.apply(diffArea, tmpDiff);
    final JSplitPane tmpSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tmpChanges, tmpDiff);
    tmpSplitPane.setDividerLocation(460);
    add(tmpSplitPane, BorderLayout.CENTER);
    updateState();
  }

  private void addAction(final JPanel aPanel, final String aText, final String aToolTip, final Runnable anAction) {
    final JButton tmpButton = new JButton(aText);
    tmpButton.setToolTipText(aToolTip);
    tmpButton.addActionListener(anEvent -> anAction.run());
    aPanel.add(tmpButton);
    actionButtons.add(tmpButton);
  }

  /**
   * @param aFolder the current folder
   */
  public void setFolder(final File aFolder) {
    folder = aFolder;
    client = null;
    status = null;
    tableModel.setChanges(Collections.emptyList());
    refresh();
  }

  /**
   * Reads the status again.
   */
  public void refresh() {
    if (folder == null) {
      return;
    }
    final File tmpFolder = folder;
    execute("Reading the status...", () -> {
      final GitClient tmpClient = GitClient.open(tmpFolder);
      return new Object[] { tmpClient, tmpClient == null ? null : tmpClient.getStatus() };
    }, aResult -> {
      if (tmpFolder.equals(folder)) {
        client = (GitClient) aResult[0];
        status = (GitStatus) aResult[1];
        tableModel.setChanges(status == null ? Collections.emptyList() : status.getChanges());
        showDiff();
      }
    }, false);
  }

  private void showDiff() {
    final int tmpRow = table.getSelectedRow();
    if (tmpRow < 0 || client == null) {
      setDiff("");
      return;
    }
    final GitChange tmpChange = tableModel.changes.get(tmpRow);
    final GitClient tmpClient = client;
    final GitStatus tmpStatus = status;
    executor.execute(() -> {
      String tmpDiff;
      try {
        tmpDiff = tmpClient.getDiff(tmpChange, tmpStatus);
      } catch (final GitException e) {
        tmpDiff = e.getMessage();
      }
      final String tmpText = tmpDiff;
      SwingUtilities.invokeLater(() -> {
        final int tmpCurrentRow = table.getSelectedRow();
        if (tmpCurrentRow >= 0 && tableModel.changes.get(tmpCurrentRow) == tmpChange) {
          setDiff(tmpText);
        }
      });
    });
  }

  private void setDiff(final String aDiff) {
    diffArea.removeAllLineHighlights();
    diffArea.setText(aDiff);
    diffArea.setCaretPosition(0);

    boolean tmpHeader = true;
    final String[] tmpLines = diffArea.getText().split("\n", -1);
    for (int i = 0; i < tmpLines.length; i++) {
      Color tmpColor = null;
      if (tmpLines[i].startsWith("@@")) {
        tmpHeader = false;
        tmpColor = EditorTheme.getColor("diff.hunkBackground");
      } else if (tmpLines[i].startsWith("diff ")) {
        tmpHeader = true;
      } else if (!tmpHeader && tmpLines[i].startsWith("+")) {
        tmpColor = EditorTheme.getColor("diff.addedBackground");
      } else if (!tmpHeader && tmpLines[i].startsWith("-")) {
        tmpColor = EditorTheme.getColor("diff.removedBackground");
      }
      if (tmpColor != null) {
        try {
          diffArea.addLineHighlight(i, tmpColor);
        } catch (final BadLocationException e) {
          LOG.debug("Can't highlight line " + i, e);
        }
      }
    }
  }

  private void commit(final boolean aPushFlag) {
    final List<GitChange> tmpChanges = tableModel.getCheckedChanges();
    final String tmpMessage = messageArea.getText().trim();
    if (tmpChanges.isEmpty() || tmpMessage.isEmpty()) {
      JOptionPane.showMessageDialog(this,
          tmpChanges.isEmpty() ? "Check at least one file to commit." : "Please enter a commit message.", TITLE,
          JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    for (final GitChange tmpChange : tmpChanges) {
      if (tmpChange.getKind() == Kind.CONFLICT && JOptionPane.showConfirmDialog(this,
          "'" + tmpChange.getPath() + "' has merge conflicts.\nAre all the conflicts in the checked files resolved?",
          TITLE, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
        return;
      }
    }
    if (!saveAction.getAsBoolean()) {
      return;
    }

    final GitClient tmpClient = client;
    execute("Commit...", () -> tmpClient.commit(tmpChanges, tmpMessage), anOutput -> {
      messageArea.setText("");
      console.accept(anOutput);
      if (aPushFlag) {
        push();
      } else {
        refresh();
      }
    }, true);
  }

  private void push() {
    final GitClient tmpClient = client;
    execute("Push...", tmpClient::push, anOutput -> {
      console.accept(anOutput);
      refresh();
    }, true);
  }

  private void pull() {
    if (!saveAction.getAsBoolean()) {
      return;
    }
    final GitClient tmpClient = client;
    execute("Pull...", tmpClient::pull, anOutput -> {
      console.accept(anOutput);
      filesChangedAction.run();
      refresh();
    }, true);
  }

  private <T> void execute(final String aTitle, final Callable<T> aTask, final Consumer<T> aSuccessAction,
      final boolean aShowErrorFlag) {
    setBusy(aTitle);
    executor.execute(() -> {
      try {
        final T tmpResult = aTask.call();
        SwingUtilities.invokeLater(() -> {
          aSuccessAction.accept(tmpResult);
          updateState();
        });
      } catch (final Exception e) {
        LOG.info("Git command failed.", e);
        SwingUtilities.invokeLater(() -> {
          updateState();
          if (aShowErrorFlag) {
            showError(e.getMessage());
            // a failed pull might change the files also
            filesChangedAction.run();
            refresh();
          } else {
            branchLabel.setText(e.getMessage());
          }
        });
      }
    });
  }

  private void showError(final String aMessage) {
    console.accept(aMessage);
    final JTextArea tmpText = new JTextArea(aMessage, 12, 70);
    tmpText.setEditable(false);
    JOptionPane.showMessageDialog(this, new JScrollPane(tmpText), TITLE, JOptionPane.ERROR_MESSAGE);
  }

  private void setBusy(final String aText) {
    branchLabel.setText(aText);
    refreshButton.setEnabled(false);
    for (final JButton tmpButton : actionButtons) {
      tmpButton.setEnabled(false);
    }
  }

  private void updateState() {
    refreshButton.setEnabled(folder != null);
    for (final JButton tmpButton : actionButtons) {
      tmpButton.setEnabled(client != null);
    }
    if (status == null) {
      branchLabel.setText(folder == null ? "No folder." : "This folder is not part of a git repository.");
      return;
    }

    final StringBuilder tmpText = new StringBuilder("Branch: ")
        .append(status.getBranch() == null ? "(detached)" : status.getBranch());
    if (status.getUpstream() == null) {
      tmpText.append("  (not pushed so far)");
    } else {
      tmpText.append("  ->  ").append(status.getUpstream());
      if (status.getAhead() > 0) {
        tmpText.append(",  ").append(status.getAhead()).append(" to push");
      }
      if (status.getBehind() > 0) {
        tmpText.append(",  ").append(status.getBehind()).append(" to pull");
      }
    }
    if (status.getChanges().isEmpty()) {
      tmpText.append(",  no changes");
    }
    branchLabel.setText(tmpText.toString());
  }

  /**
   * The table model.
   */
  private static final class ChangeTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS = { "", "Status", "File" };

    private transient List<GitChange> changes = Collections.emptyList();
    private transient Map<String, Boolean> checked = new HashMap<>();

    private void setChanges(final List<GitChange> aChanges) {
      // keep the decisions of the user
      final Map<String, Boolean> tmpChecked = new HashMap<>();
      for (final GitChange tmpChange : aChanges) {
        // the output directory is part of the new files if there is no .gitignore
        final boolean tmpDefault = tmpChange.getKind() != Kind.UNTRACKED && tmpChange.getKind() != Kind.CONFLICT;
        tmpChecked.put(tmpChange.getPath(), checked.getOrDefault(tmpChange.getPath(), tmpDefault));
      }
      changes = aChanges;
      checked = tmpChecked;
      fireTableDataChanged();
    }

    private List<GitChange> getCheckedChanges() {
      final List<GitChange> tmpResult = new ArrayList<>();
      for (final GitChange tmpChange : changes) {
        if (Boolean.TRUE.equals(checked.get(tmpChange.getPath()))) {
          tmpResult.add(tmpChange);
        }
      }
      return tmpResult;
    }

    @Override
    public int getRowCount() {
      return changes.size();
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
    public Class<?> getColumnClass(final int aColumn) {
      return aColumn == 0 ? Boolean.class : String.class;
    }

    @Override
    public boolean isCellEditable(final int aRow, final int aColumn) {
      return aColumn == 0;
    }

    @Override
    public Object getValueAt(final int aRow, final int aColumn) {
      final GitChange tmpChange = changes.get(aRow);
      switch (aColumn) {
        case 0:
          return checked.get(tmpChange.getPath());
        case 1:
          return tmpChange.getKind().getLabel();
        default:
          return tmpChange.getOriginalPath() == null ? tmpChange.getPath()
              : tmpChange.getPath() + " (was " + tmpChange.getOriginalPath() + ")";
      }
    }

    @Override
    public void setValueAt(final Object aValue, final int aRow, final int aColumn) {
      checked.put(changes.get(aRow).getPath(), (Boolean) aValue);
    }
  }
}
