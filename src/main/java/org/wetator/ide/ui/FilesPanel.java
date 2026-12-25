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
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.Action;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import org.wetator.ide.language.ProjectFiles;
import org.wetator.ide.theme.IdeIcon;

/**
 * The files of the project. There are two versions of this view: one with the tests and the configurations only and
 * another one with all the files.
 *
 * @author rbri
 */
public final class FilesPanel extends JPanel {

  private static final long serialVersionUID = 1L;

  private final JTree tree;
  private final transient Consumer<File> openAction;
  private final boolean testsOnly;
  private transient ProjectFiles projectFiles;

  /**
   * The constructor.
   *
   * @param aTestsOnlyFlag true to show only the tests and the configurations
   * @param anOpenAction called to open a file
   * @param anOpenExternalAction called to open a file with the application of the system
   * @param aRunAction the action to run the selected files
   * @param aSelectionListener informed if the selection was changed
   */
  public FilesPanel(final boolean aTestsOnlyFlag, final Consumer<File> anOpenAction,
      final Consumer<File> anOpenExternalAction, final Action aRunAction, final Runnable aSelectionListener) {
    super(new BorderLayout());
    testsOnly = aTestsOnlyFlag;
    openAction = anOpenAction;

    tree = new JTree(new DefaultTreeModel(null));
    tree.setCellRenderer(new FileRenderer());
    tree.setToggleClickCount(2);
    tree.addTreeSelectionListener(anEvent -> aSelectionListener.run());
    tree.addTreeWillExpandListener(new TreeWillExpandListener() {
      @Override
      public void treeWillExpand(final TreeExpansionEvent anEvent) {
        ((FileNode) anEvent.getPath().getLastPathComponent()).load(FilesPanel.this::list);
      }

      @Override
      public void treeWillCollapse(final TreeExpansionEvent anEvent) {
        // nothing to do
      }
    });

    final JPopupMenu tmpMenu = new JPopupMenu();
    final JMenuItem tmpOpen = new JMenuItem("Open");
    tmpOpen.addActionListener(anEvent -> openSelected());
    tmpMenu.add(tmpOpen);
    final JMenuItem tmpExternal = new JMenuItem("Open with system application");
    tmpExternal.addActionListener(anEvent -> getSelectedFiles().forEach(anOpenExternalAction));
    tmpMenu.add(tmpExternal);
    tmpMenu.addSeparator();
    tmpMenu.add(new JMenuItem(aRunAction));
    tmpMenu.addSeparator();
    final JMenuItem tmpRefresh = new JMenuItem("Refresh");
    tmpRefresh.addActionListener(anEvent -> refresh());
    tmpMenu.add(tmpRefresh);
    tree.setComponentPopupMenu(tmpMenu);

    tree.addMouseListener(new MouseAdapter() {
      @Override
      public void mousePressed(final MouseEvent anEvent) {
        // the popup menu should work for the file below the mouse
        final TreePath tmpPath = tree.getPathForLocation(anEvent.getX(), anEvent.getY());
        if (tmpPath != null && !tree.isPathSelected(tmpPath) && anEvent.getButton() != MouseEvent.BUTTON1) {
          tree.setSelectionPath(tmpPath);
        }
      }

      @Override
      public void mouseClicked(final MouseEvent anEvent) {
        if (anEvent.getClickCount() == 2 && anEvent.getButton() == MouseEvent.BUTTON1) {
          openSelected();
        }
      }
    });
    tree.addKeyListener(new KeyAdapter() {
      @Override
      public void keyPressed(final KeyEvent anEvent) {
        if (anEvent.getKeyCode() == KeyEvent.VK_ENTER) {
          openSelected();
        }
      }
    });
    add(new JScrollPane(tree), BorderLayout.CENTER);
  }

  /**
   * @param aFolder the folder to show
   */
  public void setFolder(final File aFolder) {
    projectFiles = new ProjectFiles(aFolder);
    final FileNode tmpRoot = new FileNode(aFolder);
    tmpRoot.load(this::list);
    tree.setModel(new DefaultTreeModel(tmpRoot));
  }

  /**
   * Reads the files again; the expanded folders stay open and the selection is the same.
   */
  public void refresh() {
    final FileNode tmpRoot = (FileNode) tree.getModel().getRoot();
    if (tmpRoot == null) {
      return;
    }
    final Set<File> tmpExpanded = new HashSet<>();
    for (int i = 0; i < tree.getRowCount(); i++) {
      if (tree.isExpanded(i)) {
        tmpExpanded.add(((FileNode) tree.getPathForRow(i).getLastPathComponent()).getFile());
      }
    }
    final Set<File> tmpSelected = new HashSet<>(getSelectedFiles());
    setFolder(tmpRoot.getFile());
    // the number of rows grows while expanding
    for (int i = 0; i < tree.getRowCount(); i++) {
      if (tmpExpanded.contains(((FileNode) tree.getPathForRow(i).getLastPathComponent()).getFile())) {
        tree.expandRow(i);
      }
      if (tmpSelected.contains(((FileNode) tree.getPathForRow(i).getLastPathComponent()).getFile())) {
        tree.addSelectionRow(i);
      }
    }
  }

  private List<File> list(final File aDirectory) {
    if (testsOnly) {
      return projectFiles.list(aDirectory);
    }
    final List<File> tmpResult = new ArrayList<>(ProjectFiles.listSorted(aDirectory));
    // the internal files of git are never of interest
    tmpResult.removeIf(aFile -> ".git".equals(aFile.getName()));
    return tmpResult;
  }

  private void openSelected() {
    for (final File tmpFile : getSelectedFiles()) {
      if (tmpFile.isFile()) {
        openAction.accept(tmpFile);
      }
    }
  }

  /**
   * @return the selected files and folders
   */
  public List<File> getSelectedFiles() {
    final List<File> tmpResult = new ArrayList<>();
    final TreePath[] tmpPaths = tree.getSelectionPaths();
    if (tmpPaths != null) {
      for (final TreePath tmpPath : tmpPaths) {
        tmpResult.add(((FileNode) tmpPath.getLastPathComponent()).getFile());
      }
    }
    return tmpResult;
  }

  /**
   * A file or a folder; the content of a folder is loaded on demand.
   */
  private static final class FileNode extends DefaultMutableTreeNode {
    private static final long serialVersionUID = 1L;

    private boolean loaded;

    private FileNode(final File aFile) {
      super(aFile, aFile.isDirectory());
    }

    private File getFile() {
      return (File) getUserObject();
    }

    private void load(final Function<File, List<File>> aContent) {
      if (loaded) {
        return;
      }
      loaded = true;
      for (final File tmpFile : aContent.apply(getFile())) {
        add(new FileNode(tmpFile));
      }
    }

    @Override
    public boolean isLeaf() {
      return !getAllowsChildren();
    }
  }

  /**
   * Shows only the name.
   */
  private static final class FileRenderer extends DefaultTreeCellRenderer {
    private static final long serialVersionUID = 1L;

    @Override
    public Component getTreeCellRendererComponent(final JTree aTree, final Object aValue, final boolean aSelected,
        final boolean anExpanded, final boolean aLeaf, final int aRow, final boolean aFocus) {
      final Object tmpFile = ((DefaultMutableTreeNode) aValue).getUserObject();
      final String tmpText = tmpFile instanceof File ? ((File) tmpFile).getName() : "";
      super.getTreeCellRendererComponent(aTree, tmpText, aSelected, anExpanded, aLeaf, aRow, aFocus);
      if (tmpFile instanceof File) {
        setIcon((aLeaf ? IdeIcon.forFile((File) tmpFile) : IdeIcon.FOLDER).getSmall());
        setIconTextGap(6);
      }
      return this;
    }
  }
}
