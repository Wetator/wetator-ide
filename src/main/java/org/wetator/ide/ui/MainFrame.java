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
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.TextEditorPane;
import org.wetator.ide.browser.BrowserPanel;
import org.wetator.ide.editor.ScriptEditor;
import org.wetator.ide.git.GitPanel;
import org.wetator.ide.language.CommandCatalog;
import org.wetator.ide.language.ConfigurationLocator;
import org.wetator.ide.language.ProjectFiles;
import org.wetator.ide.language.WettParser;
import org.wetator.ide.runner.Breakpoint;
import org.wetator.ide.runner.IRunnerListener;
import org.wetator.ide.runner.RunModel;
import org.wetator.ide.runner.RunModel.Entry;
import org.wetator.ide.runner.RunModel.Status;
import org.wetator.ide.runner.RunnerClasspath;
import org.wetator.ide.runner.RunnerCommand;
import org.wetator.ide.runner.RunnerMessage;
import org.wetator.ide.runner.RunnerProcess;
import org.wetator.ide.theme.AppIcon;
import org.wetator.ide.theme.ContextMenus;
import org.wetator.ide.theme.EditorTheme;
import org.wetator.ide.theme.IdeIcon;

/**
 * The main window.
 *
 * @author rbri
 */
public final class MainFrame extends JFrame {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(MainFrame.class);

  private static final String TITLE = "Wetator IDE";
  private static final String WEBSITE_URL = "https://www.wetator.org/";
  private static final String ISSUES_URL = "https://github.com/Wetator/wetator-ide/issues";
  private static final String PREFERENCE_FOLDER = "folder";
  private static final String PREFERENCE_BOUNDS = "bounds";
  private static final int MAX_PATH_LENGTH = 60;
  private static final int MAX_CONSOLE_LENGTH = 1_000_000;
  private static final int MAX_TEXT_LENGTH = 5_000_000;
  private static final int TEXT_CHECK_LENGTH = 8192;

  private final transient Preferences preferences = Preferences.userNodeForPackage(MainFrame.class);

  private final transient RecentFiles recentFiles = new RecentFiles(preferences, "file");
  private final transient RecentFiles recentFolders = new RecentFiles(preferences, "folder");

  private final JTabbedPane editorTabs = new JTabbedPane();
  private final JTabbedPane leftTabs = new JTabbedPane();
  private final JTabbedPane bottomTabs = new JTabbedPane();
  private final FilesPanel testsPanel;
  private final FilesPanel filesPanel;
  private final BrowserPanel browserPanel;
  private final ResultsPanel resultsPanel;
  private final GitPanel gitPanel;
  private final JTextArea console = new JTextArea();
  private final JLabel statusLabel = new JLabel(" ");

  private final transient Action newAction;
  private final transient Action openAction;
  private final transient Action newProjectAction;
  private final transient Action openProjectAction;
  private final transient Action openConfigAction;
  private final transient Action saveAction;
  private final transient Action saveAllAction;
  private final transient Action runAction;
  private final transient Action runStepAction;
  private final transient Action runSelectedAction;
  private final transient Action stepAction;
  private final transient Action resumeAction;
  private final transient Action pauseAction;
  private final transient Action stopAction;
  private final transient Action breakpointAction;
  private final transient Action removeBreakpointsAction;
  private final transient Action showReportAction;
  private final transient Action openReportAction;

  private final transient ProjectDialogs projectDialogs = new ProjectDialogs(this);
  private JComponent content;
  private StartPanel startPanel;
  private File browserDir;
  /** The directory of the project; null as long as the start page is visible. */
  private File folder;
  private transient RunnerProcess runner;
  private transient RunModel runModel = new RunModel();
  private boolean waiting;
  private boolean showPageBefore;
  /** The breakpoints for the content on disk; the editors have the ones for the current text. */
  private final transient Map<File, Set<Integer>> breakpoints = new HashMap<>();

  /**
   * The constructor.
   */
  public MainFrame() {
    super(TITLE);
    setIconImages(AppIcon.createImages());
    final int tmpMenuMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

    browserPanel = new BrowserPanel();
    resultsPanel = new ResultsPanel(this::showEntry, this::showReport, this::openReport);
    gitPanel = new GitPanel(this::saveAll, this::filesChanged, this::appendToConsole);

    newAction = createAction("New test...", null, "Create a new wett file", KeyEvent.VK_N, tmpMenuMask,
        this::createFile);
    openAction = createAction("Open file...", null, "Open a file", KeyEvent.VK_O, tmpMenuMask,
        this::chooseFile);
    newProjectAction = createAction("New project...", null, "Create a directory with a configuration", KeyEvent.VK_N,
        tmpMenuMask | InputEvent.SHIFT_DOWN_MASK, this::createProject);
    openProjectAction = createAction("Open project...", null, "Open a directory with a configuration", KeyEvent.VK_O,
        tmpMenuMask | InputEvent.SHIFT_DOWN_MASK, () -> openProject(projectDialogs.open(getProjectParent())));
    openConfigAction = createAction("Open configuration", null,
        "Open the configuration used for the current file", 0, 0, this::openConfiguration);
    saveAction = createAction("Save", IdeIcon.SAVE, "Save the current file", KeyEvent.VK_S, tmpMenuMask, () -> {
      final ScriptEditor tmpEditor = getCurrentEditor();
      if (tmpEditor != null) {
        save(tmpEditor);
      }
    });
    saveAllAction = createAction("Save all", IdeIcon.SAVE_ALL, "Save all files", KeyEvent.VK_S,
        tmpMenuMask | InputEvent.SHIFT_DOWN_MASK, this::saveAll);
    final Action tmpCloseAction = createAction("Close", null, "Close the current file", KeyEvent.VK_W, tmpMenuMask,
        () -> closeEditor(getCurrentEditor()));

    // the same keys as used by eclipse
    runAction = createAction("Run", IdeIcon.RUN, "Run the current file", KeyEvent.VK_F11, InputEvent.CTRL_DOWN_MASK,
        () -> runCurrentFile(false));
    runStepAction = createAction("Run steps", IdeIcon.RUN_STEP,
        "Run the current file and wait before every command", KeyEvent.VK_F11, 0, () -> runCurrentFile(true));
    runSelectedAction = createAction("Run selected", IdeIcon.RUN_SELECTED,
        "Run all the tests selected on the left; for a folder all tests inside",
        KeyEvent.VK_F11, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, this::runSelected);
    testsPanel = createFilesPanel(true);
    filesPanel = createFilesPanel(false);
    stepAction = createAction("Step", IdeIcon.STEP, "Execute the next command", KeyEvent.VK_F6, 0,
        () -> sendCommand(RunnerCommand.STEP));
    resumeAction = createAction("Resume", IdeIcon.RESUME, "Continue without waiting", KeyEvent.VK_F8, 0,
        () -> sendCommand(RunnerCommand.RESUME));
    pauseAction = createAction("Pause", IdeIcon.PAUSE, "Wait before the next command", KeyEvent.VK_F7, 0,
        () -> sendCommand(RunnerCommand.PAUSE));
    stopAction = createAction("Stop", IdeIcon.STOP, "Stop the run", KeyEvent.VK_F2, InputEvent.CTRL_DOWN_MASK, () -> {
      if (runner != null) {
        runner.stop();
      }
    });

    breakpointAction = createAction("Toggle breakpoint", null,
        "Set or remove a breakpoint for the current command", KeyEvent.VK_B,
        InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, this::toggleBreakpoint);
    removeBreakpointsAction = createAction("Remove all breakpoints", null, "Remove the breakpoints of all files", 0, 0,
        this::removeBreakpoints);

    showReportAction = createAction("Show report", null, "Show the report of the last run in the preview", 0, 0,
        this::showReport);
    openReportAction = createAction("Open report in browser", null,
        "Open the report of the last run with the default browser of the system", 0, 0, this::openReport);

    final Action tmpExitAction = createAction("Exit", null, "Close the application", 0, 0, this::exit);
    final JMenu tmpFileMenu = createMenu("File", newProjectAction, openProjectAction, null, newAction, openAction,
        openConfigAction, null, saveAction, saveAllAction, tmpCloseAction, null, tmpExitAction);
    // below the other open actions
    tmpFileMenu.insert(createRecentMenu(), 6);
    setJMenuBar(createMenuBar(tmpFileMenu,
        createMenu("Run", runAction, runStepAction, runSelectedAction, null, stepAction, resumeAction, pauseAction,
            stopAction, null, breakpointAction, removeBreakpointsAction, null, showReportAction, openReportAction),
        createHelpMenu()));
    createContent();
    updateActions();
    registerRunKeys(runAction, runStepAction, runSelectedAction, stepAction, resumeAction, pauseAction, stopAction);

    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    addWindowListener(new WindowAdapter() {
      @Override
      public void windowClosing(final WindowEvent anEvent) {
        exit();
      }
    });
    restoreBounds();
  }

  private FilesPanel createFilesPanel(final boolean aTestsOnlyFlag) {
    return new FilesPanel(aTestsOnlyFlag, this::openByUser, browserPanel::openExternal, runSelectedAction,
        this::updateActions);
  }

  private JMenu createRecentMenu() {
    final JMenu tmpMenu = new JMenu("Open recent");
    // always show the current state
    tmpMenu.addMenuListener(new MenuListener() {
      @Override
      public void menuSelected(final MenuEvent anEvent) {
        tmpMenu.removeAll();
        if (folder != null) {
          addRecent(tmpMenu, recentFiles.getExisting(), MainFrame.this::openByUser);
        }
        if (runner == null) {
          addRecent(tmpMenu, getRecentProjects(), MainFrame.this::openProject);
        }
        final JMenuItem tmpClear = new JMenuItem(tmpMenu.getItemCount() == 0 ? "No files" : "Clear list");
        tmpClear.setEnabled(tmpMenu.getItemCount() > 0);
        tmpClear.addActionListener(aClearEvent -> {
          recentFiles.clear();
          recentFolders.clear();
        });
        tmpMenu.add(tmpClear);
      }

      @Override
      public void menuDeselected(final MenuEvent anEvent) {
        // nothing to do
      }

      @Override
      public void menuCanceled(final MenuEvent anEvent) {
        // nothing to do
      }
    });
    return tmpMenu;
  }

  private static void addRecent(final JMenu aMenu, final List<File> aFiles, final Consumer<File> anOpenAction) {
    for (final File tmpFile : aFiles) {
      final String tmpDirectory = tmpFile.getParent() == null ? "" : tmpFile.getParent();
      final JMenuItem tmpItem = new JMenuItem(
          tmpFile.getName() + "   (" + StringUtils.abbreviateMiddle(tmpDirectory, "...", MAX_PATH_LENGTH) + ")",
          (tmpFile.isDirectory() ? IdeIcon.FOLDER : IdeIcon.forFile(tmpFile)).getSmall());
      tmpItem.setToolTipText(tmpFile.getPath());
      tmpItem.addActionListener(anEvent -> anOpenAction.accept(tmpFile));
      aMenu.add(tmpItem);
    }
    if (!aFiles.isEmpty()) {
      aMenu.addSeparator();
    }
  }

  private JMenu createHelpMenu() {
    final Action tmpWebsiteAction = createAction("Wetator website", null, "Open the Wetator website", 0, 0,
        () -> openUrl(WEBSITE_URL));
    final Action tmpDocumentationAction = createAction("Online documentation", null,
        "Open the documentation of Wetator", KeyEvent.VK_F1, 0, () -> openUrl(WEBSITE_URL + "documentation/"));
    final Action tmpSupportAction = createAction("Contact support", null, "Open the support page", 0, 0,
        () -> openUrl(WEBSITE_URL + "support/"));
    final Action tmpIssueAction = createAction("Report a problem with the IDE", null,
        "Open the issues of the Wetator IDE", 0, 0, () -> openUrl(ISSUES_URL));
    final Action tmpLicenseAction = createAction("License", null, "Open the license page", 0, 0,
        () -> openUrl(WEBSITE_URL + "about/license/"));
    final Action tmpAboutAction = createAction("About Wetator IDE", null, "Show the version information", 0, 0,
        () -> new AboutDialog(this, browserPanel.getChromiumVersion()).setVisible(true));
    return createMenu("Help", tmpWebsiteAction, tmpDocumentationAction, tmpSupportAction, null, tmpIssueAction, null,
        tmpLicenseAction, tmpAboutAction);
  }

  private void openUrl(final String anUrl) {
    try {
      Desktop.getDesktop().browse(URI.create(anUrl));
    } catch (final IOException | UnsupportedOperationException e) {
      LOG.warn("Can't open '" + anUrl + "'.", e);
      // allow to copy the url at least
      JOptionPane.showInputDialog(this, "The browser can't be started. Please open this page:", TITLE,
          JOptionPane.INFORMATION_MESSAGE, null, null, anUrl);
    }
  }

  private void createContent() {
    editorTabs.putClientProperty("JTabbedPane.tabClosable", Boolean.TRUE);
    editorTabs.putClientProperty("JTabbedPane.tabCloseCallback",
        (BiConsumer<JTabbedPane, Integer>) (aTabs, anIndex) -> closeEditor(
            (ScriptEditor) aTabs.getComponentAt(anIndex)));
    editorTabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
    editorTabs.addChangeListener(anEvent -> updateActions());

    console.setEditable(false);
    console.setFont(EditorTheme.getFont());
    ContextMenus.install(console);
    leftTabs.addTab("Tests", null, testsPanel, "The tests and the configurations");
    leftTabs.addTab("All files", null, filesPanel, "All files of the project");
    leftTabs.addChangeListener(anEvent -> {
      refreshFiles();
      updateActions();
    });
    bottomTabs.addTab("Results", resultsPanel);
    bottomTabs.addTab("Git changes", gitPanel);
    bottomTabs.addTab("Console", new JScrollPane(console));
    bottomTabs.addChangeListener(anEvent -> {
      if (bottomTabs.getSelectedComponent() == gitPanel) {
        gitPanel.refresh();
      }
    });

    // the embedded browser is a native window; allow to make it small again
    browserPanel.setMinimumSize(new Dimension(120, 80));

    final JSplitPane tmpEditorSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, editorTabs, browserPanel);
    tmpEditorSplit.setResizeWeight(0.5);
    tmpEditorSplit.setDividerLocation(620);
    final JSplitPane tmpRightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tmpEditorSplit, bottomTabs);
    tmpRightSplit.setResizeWeight(0.65);
    tmpRightSplit.setDividerLocation(500);
    final JSplitPane tmpMainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftTabs, tmpRightSplit);
    tmpMainSplit.setDividerLocation(260);

    final JToolBar tmpToolBar = new JToolBar();
    tmpToolBar.setFloatable(false);
    addButtons(tmpToolBar, saveAction, saveAllAction, null, runAction, runStepAction, runSelectedAction, null,
        stepAction, resumeAction, pauseAction, stopAction);

    add(tmpToolBar, BorderLayout.PAGE_START);
    // visible if there is a project
    content = tmpMainSplit;
    add(statusLabel, BorderLayout.PAGE_END);
  }

  private static Action createAction(final String aName, final IdeIcon anIcon, final String aToolTip, final int aKeyCode,
      final int aModifiers, final Runnable aRunnable) {
    final Action tmpAction = new AbstractAction(aName) {
      private static final long serialVersionUID = 1L;

      @Override
      public void actionPerformed(final ActionEvent anEvent) {
        aRunnable.run();
      }
    };
    if (anIcon != null) {
      tmpAction.putValue(Action.SMALL_ICON, anIcon.getSmall());
      tmpAction.putValue(Action.LARGE_ICON_KEY, anIcon.getLarge());
    }
    String tmpToolTip = aToolTip;
    if (aKeyCode != 0) {
      final KeyStroke tmpKeyStroke = KeyStroke.getKeyStroke(aKeyCode, aModifiers);
      tmpAction.putValue(Action.ACCELERATOR_KEY, tmpKeyStroke);
      final String tmpModifiers = InputEvent.getModifiersExText(aModifiers);
      tmpToolTip += " (" + (tmpModifiers.isEmpty() ? "" : tmpModifiers + "+") + KeyEvent.getKeyText(aKeyCode) + ")";
    }
    tmpAction.putValue(Action.SHORT_DESCRIPTION, tmpToolTip);
    return tmpAction;
  }

  /**
   * Some of the swing components (e.g. the split pane) and the editor use the same keys; therefore the accelerators of
   * the menu are not reliable.
   */
  private void registerRunKeys(final Action... anActions) {
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(anEvent -> {
      if (anEvent.getID() != KeyEvent.KEY_PRESSED || !isActive()) {
        return false;
      }
      final KeyStroke tmpKeyStroke = KeyStroke.getKeyStrokeForEvent(anEvent);
      for (final Action tmpAction : anActions) {
        if (tmpKeyStroke.equals(tmpAction.getValue(Action.ACCELERATOR_KEY))) {
          if (tmpAction.isEnabled()) {
            tmpAction.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, null));
          }
          return true;
        }
      }
      return false;
    });
  }

  private static JMenu createMenu(final String aName, final Action... anActions) {
    final JMenu tmpMenu = new JMenu(aName);
    for (final Action tmpAction : anActions) {
      if (tmpAction == null) {
        tmpMenu.addSeparator();
      } else {
        tmpMenu.add(tmpAction);
      }
    }
    return tmpMenu;
  }

  private static JMenuBar createMenuBar(final JMenu... aMenus) {
    final JMenuBar tmpMenuBar = new JMenuBar();
    for (final JMenu tmpMenu : aMenus) {
      tmpMenuBar.add(tmpMenu);
    }
    return tmpMenuBar;
  }

  private static void addButtons(final JToolBar aToolBar, final Action... anActions) {
    for (final Action tmpAction : anActions) {
      if (tmpAction == null) {
        aToolBar.addSeparator();
      } else {
        final JButton tmpButton = aToolBar.add(tmpAction);
        tmpButton.setFocusable(false);
        tmpButton.setHideActionText(false);
        tmpButton.setHorizontalTextPosition(SwingConstants.CENTER);
        tmpButton.setVerticalTextPosition(SwingConstants.BOTTOM);
      }
    }
  }

  /**
   * Opens the last project or shows the start page if there is none.
   *
   * @param aFolder the project to open or null to use the last one
   * @param aBrowserDir the directory for the browser binaries
   */
  public void start(final File aFolder, final File aBrowserDir) {
    browserDir = aBrowserDir;

    final String tmpLast = preferences.get(PREFERENCE_FOLDER, "");
    if (aFolder == null && !tmpLast.isEmpty() && ConfigurationLocator.isProject(new File(tmpLast))) {
      openProject(new File(tmpLast));
      return;
    }

    startPanel = new StartPanel(openProjectAction, newProjectAction, getRecentProjects(), this::openProject);
    add(startPanel, BorderLayout.CENTER);
    revalidate();
    if (aFolder != null) {
      openProject(projectDialogs.ensureProject(aFolder));
    }
  }

  // ---------------------------------------------------------------- project

  private List<File> getRecentProjects() {
    final List<File> tmpResult = new ArrayList<>(recentFolders.getExisting());
    tmpResult.removeIf(aFolder -> !ConfigurationLocator.isProject(aFolder));
    return tmpResult;
  }

  private File getProjectParent() {
    return folder == null ? null : folder.getParentFile();
  }

  private void createProject() {
    final File tmpProject = projectDialogs.create(getProjectParent());
    if (openProject(tmpProject)) {
      // there are more settings than the base url
      openByUser(new File(tmpProject, ConfigurationLocator.CONFIG_FILE_NAME));
    }
  }

  /**
   * Opens a project; everything from the current project is closed.
   *
   * @param aProject the directory of the project; null if the user has canceled the selection
   * @return false if canceled
   */
  private boolean openProject(final File aProject) {
    if (aProject == null || runner != null) {
      return false;
    }
    final File tmpProject = aProject.getAbsoluteFile();
    if (tmpProject.equals(folder)) {
      filesChanged();
      return true;
    }
    // ask before closing the first one
    if (!confirmUnsaved()) {
      return false;
    }
    editorTabs.removeAll();
    clearRun();
    statusLabel.setText(" ");

    if (folder == null) {
      showContent();
    }
    folder = tmpProject;
    preferences.put(PREFERENCE_FOLDER, folder.getPath());
    recentFolders.add(folder);
    setTitle(folder.getName() + " - " + TITLE);
    testsPanel.setFolder(folder);
    filesPanel.setFolder(folder);
    gitPanel.setFolder(folder);
    updateActions();
    return true;
  }

  private void showContent() {
    if (startPanel != null) {
      remove(startPanel);
      startPanel = null;
    }
    add(content, BorderLayout.CENTER);
    revalidate();
    repaint();
    // needs a visible parent
    browserPanel.start(browserDir);
  }

  // ---------------------------------------------------------------- files

  private void chooseFile() {
    final JFileChooser tmpChooser = createFileChooser();
    tmpChooser.setFileFilter(new FileNameExtensionFilter("Wetator tests and configurations", "wett", "config",
        "variables"));
    if (tmpChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
      openByUser(tmpChooser.getSelectedFile());
    }
  }

  private void openConfiguration() {
    final ScriptEditor tmpEditor = getCurrentEditor();
    // only the directory is of interest
    final File tmpStart = tmpEditor == null ? new File(folder, ConfigurationLocator.CONFIG_FILE_NAME)
        : tmpEditor.getFile();
    final File tmpConfig = getConfiguration(tmpStart);
    if (tmpConfig != null) {
      openByUser(tmpConfig);
    }
  }

  private void createFile() {
    final JFileChooser tmpChooser = createFileChooser();
    if (tmpChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
      return;
    }
    File tmpFile = tmpChooser.getSelectedFile();
    if (!tmpFile.getName().toLowerCase(Locale.ROOT).endsWith(WettParser.FILE_EXTENSION)) {
      tmpFile = new File(tmpFile.getParentFile(), tmpFile.getName() + WettParser.FILE_EXTENSION);
    }
    try {
      // an already existing file is opened
      if (tmpFile.createNewFile()) {
        refreshFiles();
      }
      openByUser(tmpFile);
    } catch (final IOException e) {
      showError("Can't create '" + tmpFile + "'.", e);
    }
  }

  private JFileChooser createFileChooser() {
    final ScriptEditor tmpEditor = getCurrentEditor();
    final JFileChooser tmpChooser = new JFileChooser(tmpEditor == null ? folder : tmpEditor.getFile().getParentFile());
    tmpChooser.setFileFilter(new FileNameExtensionFilter("Wetator tests (*.wett)", "wett"));
    return tmpChooser;
  }

  /**
   * In contrast to the files opened during a run these are the ones the user likes to see again.
   */
  private void openByUser(final File aFile) {
    openFile(aFile);
    if (aFile.isFile()) {
      recentFiles.add(aFile);
    }
  }

  /**
   * Opens a file or activates the editor if the file is already open.
   *
   * @param aFile the file
   */
  public void openFile(final File aFile) {
    final File tmpFile = aFile.getAbsoluteFile();
    ScriptEditor tmpEditor = findEditor(tmpFile);
    if (tmpEditor == null) {
      if (!tmpFile.isFile()) {
        JOptionPane.showMessageDialog(this, "The file '" + tmpFile + "' does not exist.", TITLE,
            JOptionPane.WARNING_MESSAGE);
        return;
      }
      if (!isEditable(tmpFile)) {
        browserPanel.openExternal(tmpFile);
        return;
      }
      try {
        tmpEditor = new ScriptEditor(tmpFile);
      } catch (final IOException e) {
        showError("Can't read '" + tmpFile + "'.", e);
        return;
      }
      tmpEditor.setCatalog(loadCatalog(tmpFile));
      tmpEditor.setResultListener(aLine -> {
        final Entry tmpEntry = runModel.getWorstEntry(tmpFile, aLine);
        if (tmpEntry != null) {
          resultsPanel.select(tmpEntry);
        }
      });
      tmpEditor.setPageListener((aLine, aBeforeFlag) -> {
        final Entry tmpEntry = runModel.getWorstEntry(tmpFile, aLine);
        if (tmpEntry != null) {
          // the selection shows the page
          showPageBefore = aBeforeFlag;
          resultsPanel.select(tmpEntry);
          showPageBefore = false;
        }
      });
      final ScriptEditor tmpNewEditor = tmpEditor;
      tmpEditor.setBreakpoints(breakpoints.getOrDefault(tmpFile, Collections.emptySet()));
      tmpEditor.setBreakpointListener(() -> {
        storeBreakpoints(tmpNewEditor);
        breakpointsChanged();
      });
      tmpEditor.getTextPane().addPropertyChangeListener(TextEditorPane.DIRTY_PROPERTY,
          anEvent -> {
            updateTitle(tmpNewEditor);
            updateActions();
          });
      editorTabs.addTab(tmpFile.getName(), null, tmpEditor, tmpFile.getPath());
      for (final Entry tmpEntry : runModel.getWorstEntries(tmpFile)) {
        showResult(tmpEditor, tmpEntry);
        showPageIcons(tmpEditor, tmpEntry);
      }
    }
    editorTabs.setSelectedComponent(tmpEditor);
    tmpEditor.getTextPane().requestFocusInWindow();
  }

  /**
   * Everything else is opened with the application of the system.
   */
  private static boolean isEditable(final File aFile) {
    if (ProjectFiles.isTest(aFile) || ConfigurationLocator.isConfiguration(aFile)) {
      return true;
    }
    final String tmpName = aFile.getName().toLowerCase(Locale.ROOT);
    if (tmpName.endsWith(".html") || tmpName.endsWith(".htm") || aFile.length() > MAX_TEXT_LENGTH) {
      return false;
    }
    try (InputStream tmpInput = new FileInputStream(aFile)) {
      for (final byte tmpByte : tmpInput.readNBytes(TEXT_CHECK_LENGTH)) {
        if (tmpByte == 0) {
          return false;
        }
      }
      return true;
    } catch (final IOException e) {
      // the editor informs about the problem
      return true;
    }
  }

  private CommandCatalog loadCatalog(final File aFile) {
    final CommandCatalog tmpCatalog = CommandCatalog.load(ConfigurationLocator.find(aFile, folder));
    for (final String tmpProblem : tmpCatalog.getProblems()) {
      appendToConsole(tmpProblem);
    }
    return tmpCatalog;
  }

  private void updateCatalogs() {
    for (final ScriptEditor tmpEditor : getEditors()) {
      tmpEditor.setCatalog(loadCatalog(tmpEditor.getFile()));
    }
  }

  private List<ScriptEditor> getEditors() {
    final List<ScriptEditor> tmpResult = new ArrayList<>();
    for (int i = 0; i < editorTabs.getTabCount(); i++) {
      tmpResult.add((ScriptEditor) editorTabs.getComponentAt(i));
    }
    return tmpResult;
  }

  private ScriptEditor findEditor(final File aFile) {
    for (final ScriptEditor tmpEditor : getEditors()) {
      if (tmpEditor.getFile().equals(aFile)) {
        return tmpEditor;
      }
    }
    return null;
  }

  private ScriptEditor getCurrentEditor() {
    return (ScriptEditor) editorTabs.getSelectedComponent();
  }

  private void updateTitle(final ScriptEditor anEditor) {
    final int tmpIndex = editorTabs.indexOfComponent(anEditor);
    if (tmpIndex >= 0) {
      editorTabs.setTitleAt(tmpIndex, (anEditor.isDirty() ? "*" : "") + anEditor.getFile().getName());
    }
  }

  private boolean save(final ScriptEditor anEditor) {
    try {
      if (anEditor.getTextPane().isModifiedOutsideEditor() && JOptionPane.showConfirmDialog(this,
          "'" + anEditor.getFile().getName() + "' was changed by another program.\nOverwrite these changes?", TITLE,
          JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
        return false;
      }
      anEditor.save();
      storeBreakpoints(anEditor);
      if (anEditor.isConfiguration()) {
        updateCatalogs();
        // the output directory might be a different one
        refreshFiles();
      }
      if (bottomTabs.getSelectedComponent() == gitPanel) {
        gitPanel.refresh();
      }
      return true;
    } catch (final IOException e) {
      showError("Can't write '" + anEditor.getFile() + "'.", e);
      return false;
    }
  }

  private boolean saveAll() {
    for (final ScriptEditor tmpEditor : getEditors()) {
      if (tmpEditor.isDirty() && !save(tmpEditor)) {
        return false;
      }
    }
    return true;
  }

  private void filesChanged() {
    for (final ScriptEditor tmpEditor : getEditors()) {
      try {
        tmpEditor.reloadIfChanged();
      } catch (final IOException e) {
        showError("Can't read '" + tmpEditor.getFile() + "'.", e);
      }
    }
    refreshFiles();
    updateCatalogs();
  }

  /**
   * @return false if the user has canceled
   */
  private boolean confirmUnsaved() {
    for (final ScriptEditor tmpEditor : getEditors()) {
      if (!confirmUnsaved(tmpEditor)) {
        return false;
      }
    }
    return true;
  }

  private boolean confirmUnsaved(final ScriptEditor anEditor) {
    if (!anEditor.isDirty()) {
      return true;
    }
    editorTabs.setSelectedComponent(anEditor);
    final int tmpAnswer = JOptionPane.showConfirmDialog(this, "Save '" + anEditor.getFile().getName() + "'?", TITLE,
        JOptionPane.YES_NO_CANCEL_OPTION);
    return tmpAnswer == JOptionPane.NO_OPTION || tmpAnswer == JOptionPane.YES_OPTION && save(anEditor);
  }

  private void closeEditor(final ScriptEditor anEditor) {
    if (anEditor != null && confirmUnsaved(anEditor)) {
      editorTabs.remove(anEditor);
      updateActions();
    }
  }

  private void refreshFiles() {
    ((FilesPanel) leftTabs.getSelectedComponent()).refresh();
  }

  private List<File> getSelectedFiles() {
    return ((FilesPanel) leftTabs.getSelectedComponent()).getSelectedFiles();
  }

  // ---------------------------------------------------------------- run

  private void runCurrentFile(final boolean aStepModeFlag) {
    final ScriptEditor tmpEditor = getCurrentEditor();
    if (tmpEditor != null && tmpEditor.isScript()) {
      run(Collections.singletonList(tmpEditor.getFile()), tmpEditor.getFile(), aStepModeFlag);
    }
  }

  private void runSelected() {
    final List<File> tmpFiles = new ProjectFiles(folder).findTests(getSelectedFiles());
    if (tmpFiles.isEmpty()) {
      JOptionPane.showMessageDialog(this, "There are no tests selected.", TITLE, JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    // the engine supports only one for a run
    final Set<File> tmpConfigs = new LinkedHashSet<>();
    for (final File tmpFile : tmpFiles) {
      tmpConfigs.add(ConfigurationLocator.find(tmpFile, folder));
    }
    if (tmpConfigs.size() > 1) {
      JOptionPane.showMessageDialog(this,
          "The selected tests use different configurations; please run them separately.\n\n"
              + StringUtils.join(tmpConfigs, "\n"),
          TITLE, JOptionPane.WARNING_MESSAGE);
      return;
    }
    run(tmpFiles, tmpFiles.get(0), false);
  }

  private void run(final List<File> aFiles, final File aConfigStart, final boolean aStepModeFlag) {
    if (runner != null || !saveAll()) {
      return;
    }
    final File tmpConfig = getConfiguration(aConfigStart);
    if (tmpConfig == null) {
      return;
    }
    final String tmpProblem = RunnerClasspath.describeProblem();
    if (tmpProblem != null) {
      console.setText("");
      appendToConsole(tmpProblem);
      // the important part is at the start
      console.setCaretPosition(0);
      bottomTabs.setSelectedIndex(bottomTabs.getTabCount() - 1);
      JOptionPane.showMessageDialog(this, "There are libraries missing; see the console for the details.", TITLE,
          JOptionPane.ERROR_MESSAGE);
      return;
    }

    for (final ScriptEditor tmpEditor : getEditors()) {
      tmpEditor.clearResults();
    }
    clearRun();
    resultsPanel.started();
    bottomTabs.setSelectedComponent(resultsPanel);
    statusLabel.setText(" Running with " + tmpConfig);

    try {
      runner = new RunnerProcess(tmpConfig, aFiles, aStepModeFlag, getBreakpoints(),
          new RunnerListener());
    } catch (final IOException e) {
      showError("Can't start the test run.", e);
    }
    updateActions();
  }

  private void clearRun() {
    console.setText("");
    runModel = new RunModel();
    waiting = false;
    resultsPanel.setModel(runModel);
    browserPanel.clear();
  }

  private File getConfiguration(final File aStart) {
    final File tmpConfig = ConfigurationLocator.find(aStart, folder);
    if (tmpConfig != null) {
      return tmpConfig;
    }

    if (!aStart.getAbsoluteFile().toPath().startsWith(folder.toPath())) {
      // the configuration of this project might point to a different server
      JOptionPane.showMessageDialog(this,
          "'" + aStart.getName() + "' is not part of the current project and there is no "
              + ConfigurationLocator.CONFIG_FILE_NAME + " in\n" + aStart.getAbsoluteFile().getParent()
              + "\n\nPlease open the project of this file.",
          TITLE, JOptionPane.WARNING_MESSAGE);
      return null;
    }

    // deleted in the meantime
    final File tmpProject = projectDialogs.ensureProject(folder);
    if (!folder.equals(tmpProject)) {
      openProject(tmpProject);
      return null;
    }
    refreshFiles();
    updateCatalogs();
    return ConfigurationLocator.find(aStart, folder);
  }

  private void toggleBreakpoint() {
    final ScriptEditor tmpEditor = getCurrentEditor();
    if (tmpEditor != null && !tmpEditor.toggleBreakpoint()) {
      // there is no command
      Toolkit.getDefaultToolkit().beep();
    }
  }

  private void removeBreakpoints() {
    breakpoints.clear();
    for (final ScriptEditor tmpEditor : getEditors()) {
      tmpEditor.setBreakpoints(Collections.emptySet());
    }
    breakpointsChanged();
  }

  private void storeBreakpoints(final ScriptEditor anEditor) {
    if (!anEditor.isDirty()) {
      breakpoints.put(anEditor.getFile(), anEditor.getBreakpoints());
    }
  }

  private void breakpointsChanged() {
    if (runner != null) {
      runner.setBreakpoints(getBreakpoints());
    }
    updateActions();
  }

  private List<Breakpoint> getBreakpoints() {
    final Map<File, Set<Integer>> tmpLines = new HashMap<>(breakpoints);
    for (final ScriptEditor tmpEditor : getEditors()) {
      tmpLines.put(tmpEditor.getFile(), tmpEditor.getBreakpoints());
    }
    final List<Breakpoint> tmpResult = new ArrayList<>();
    tmpLines.forEach((aFile, aLines) -> aLines.forEach(aLine -> tmpResult.add(new Breakpoint(aFile, aLine))));
    return tmpResult;
  }

  private void sendCommand(final RunnerCommand aCommand) {
    if (runner != null) {
      runner.send(aCommand);
    }
  }

  private void handleMessage(final RunnerMessage aMessage) {
    final Entry tmpEntry = runModel.handle(aMessage);
    if (tmpEntry != null) {
      resultsPanel.update(tmpEntry);
    }

    final RunnerMessage.Type tmpType = aMessage.getType();
    if (tmpType == RunnerMessage.Type.PAUSED && tmpEntry != null) {
      waiting = true;
      openFile(tmpEntry.getFile());
      final ScriptEditor tmpEditor = findEditor(tmpEntry.getFile());
      if (tmpEditor != null) {
        tmpEditor.setCurrentCommand(tmpEntry.getLine());
      }
      statusLabel.setText(" Next: " + tmpEntry.getText());
      updateActions();
    } else if (tmpType == RunnerMessage.Type.RESUMED) {
      waiting = false;
      clearCurrentCommand();
      statusLabel.setText(" Running...");
      updateActions();
    } else if (tmpType == RunnerMessage.Type.PAGE && tmpEntry != null) {
      showPage(tmpEntry);
    } else if (tmpEntry != null && !tmpEntry.isGroup() && tmpEntry.getFile() != null && runModel.isWorst(tmpEntry)) {
      final ScriptEditor tmpEditor = findEditor(tmpEntry.getFile());
      if (tmpEditor != null && tmpType == RunnerMessage.Type.COMMAND_END) {
        // the pages are complete now
        showPageIcons(tmpEditor, tmpEntry);
      } else if (tmpEditor != null) {
        showResult(tmpEditor, tmpEntry);
      }
    }
  }

  private void handleTermination(final int anExitCode) {
    runner = null;
    waiting = false;
    runModel.terminated();
    clearCurrentCommand();
    resultsPanel.finished();
    browserPanel.setReport(runModel.getReportFile());
    showReport();
    refreshFiles();
    if (runModel.getEntries().isEmpty() && anExitCode != 0) {
      bottomTabs.setSelectedIndex(bottomTabs.getTabCount() - 1);
    }
    statusLabel.setText(" Finished.  " + runModel.getSummary());
    updateActions();
  }

  private void clearCurrentCommand() {
    for (final ScriptEditor tmpEditor : getEditors()) {
      tmpEditor.setCurrentCommand(0);
    }
  }

  private static void showResult(final ScriptEditor anEditor, final Entry anEntry) {
    final Icon tmpIcon = IdeIcon.forStatus(anEntry.getStatus());
    if (tmpIcon != null && anEntry.getStatus() != Status.RUNNING && anEntry.getStatus() != Status.WAITING) {
      anEditor.setResult(anEntry.getLine(), tmpIcon,
          anEntry.getMessage().isEmpty() ? anEntry.getStatus().getLabel() : anEntry.getMessage());
    }
  }

  private static void showPageIcons(final ScriptEditor anEditor, final Entry anEntry) {
    // same as in the report; otherwise the page before is the one after the previous command
    anEditor.setPages(anEntry.getLine(), anEntry.hasUsedControl(), anEntry.getPage() != null);
  }

  private void showPage(final Entry anEntry) {
    final boolean tmpBefore = showPageBefore && anEntry.getPageBefore() != null;
    browserPanel.showPage(tmpBefore ? anEntry.getPageBefore() : anEntry.getPage(),
        (tmpBefore ? "Before" : "After") + " line " + anEntry.getLine() + ": " + anEntry.getText());
  }

  private void showEntry(final Entry anEntry) {
    if (anEntry.getPage() != null) {
      showPage(anEntry);
    }
    if (anEntry.getFile() != null && anEntry.getFile().isFile() && !waiting) {
      openFile(anEntry.getFile());
      final ScriptEditor tmpEditor = findEditor(anEntry.getFile());
      if (tmpEditor != null && anEntry.getLine() > 0) {
        tmpEditor.goToResult(anEntry.getLine());
      }
    }
  }

  private void showReport() {
    browserPanel.showReport();
  }

  private void openReport() {
    final File tmpReport = runModel.getReportFile();
    if (tmpReport != null) {
      browserPanel.openExternal(tmpReport);
    }
  }

  private void updateActions() {
    final ScriptEditor tmpEditor = getCurrentEditor();
    final boolean tmpRunning = runner != null;
    final boolean tmpProject = folder != null;
    newProjectAction.setEnabled(!tmpRunning);
    openProjectAction.setEnabled(!tmpRunning);
    newAction.setEnabled(tmpProject);
    openAction.setEnabled(tmpProject);
    openConfigAction.setEnabled(tmpProject);
    final boolean tmpScript = tmpEditor != null && tmpEditor.isScript();
    saveAction.setEnabled(tmpEditor != null && tmpEditor.isDirty());
    saveAllAction.setEnabled(getEditors().stream().anyMatch(ScriptEditor::isDirty));
    runAction.setEnabled(!tmpRunning && tmpScript);
    runStepAction.setEnabled(!tmpRunning && tmpScript);
    runSelectedAction.setEnabled(!tmpRunning && tmpProject
        && getSelectedFiles().stream().anyMatch(aFile -> aFile.isDirectory() || ProjectFiles.isTest(aFile)));
    breakpointAction.setEnabled(tmpScript);
    removeBreakpointsAction.setEnabled(!getBreakpoints().isEmpty());
    stepAction.setEnabled(tmpRunning && waiting);
    resumeAction.setEnabled(tmpRunning && waiting);
    pauseAction.setEnabled(tmpRunning && !waiting);
    stopAction.setEnabled(tmpRunning);
    final boolean tmpReport = !tmpRunning && runModel.getReportFile() != null;
    showReportAction.setEnabled(tmpReport);
    openReportAction.setEnabled(tmpReport);
  }

  // ---------------------------------------------------------------- common

  private void appendToConsole(final String aText) {
    if (console.getDocument().getLength() > MAX_CONSOLE_LENGTH) {
      console.setText("");
    }
    console.append(aText.endsWith("\n") ? aText : aText + "\n");
    console.setCaretPosition(console.getDocument().getLength());
  }

  private void showError(final String aMessage, final Exception anException) {
    LOG.error(aMessage, anException);
    JOptionPane.showMessageDialog(this, aMessage + "\n" + anException.getMessage(), TITLE, JOptionPane.ERROR_MESSAGE);
  }

  private void restoreBounds() {
    setBounds(60, 40, 1360, 860);
    final String[] tmpValues = preferences.get(PREFERENCE_BOUNDS, "").split(",");
    if (tmpValues.length == 4) {
      try {
        final int[] tmpBounds = Arrays.stream(tmpValues).mapToInt(Integer::parseInt).toArray();
        final Rectangle tmpRectangle = new Rectangle(tmpBounds[0], tmpBounds[1], tmpBounds[2], tmpBounds[3]);
        // the monitor might be gone
        if (new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()).intersects(tmpRectangle)) {
          setBounds(tmpRectangle);
        }
      } catch (final NumberFormatException e) {
        LOG.debug("Invalid bounds.", e);
      }
    }
  }

  private void exit() {
    if (runner != null) {
      if (JOptionPane.showConfirmDialog(this, "A test is still running. Stop it and exit?", TITLE,
          JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
        return;
      }
      if (runner != null) {
        runner.kill();
      }
    }
    if (!confirmUnsaved()) {
      return;
    }
    if (getExtendedState() == NORMAL) {
      preferences.put(PREFERENCE_BOUNDS, getX() + "," + getY() + "," + getWidth() + "," + getHeight());
    }
    browserPanel.dispose();
    dispose();
    System.exit(0);
  }

  /**
   * Transfers everything to the event dispatch thread.
   */
  private final class RunnerListener implements IRunnerListener {

    @Override
    public void messageReceived(final RunnerMessage aMessage) {
      SwingUtilities.invokeLater(() -> handleMessage(aMessage));
    }

    @Override
    public void outputReceived(final String aLine) {
      SwingUtilities.invokeLater(() -> appendToConsole(aLine));
    }

    @Override
    public void terminated(final int anExitCode) {
      SwingUtilities.invokeLater(() -> handleTermination(anExitCode));
    }
  }
}
