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


package org.wetator.ide.browser;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.callback.CefContextMenuParams;
import org.cef.callback.CefMenuModel;
import org.cef.handler.CefContextMenuHandlerAdapter;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.handler.CefRequestHandlerAdapter;
import org.cef.network.CefRequest;
import org.cef.network.CefRequest.TransitionType;

import me.friwi.jcefmaven.CefAppBuilder;
import me.friwi.jcefmaven.EnumProgress;

/**
 * Shows the pages stored by the engine using an embedded Chromium.<br>
 * The Chromium binaries are downloaded once. If this is not possible the pages can still be opened with the browser of
 * the system.
 *
 * @author rbri
 */
public final class BrowserPanel extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final Logger LOG = LogManager.getLogger(BrowserPanel.class);

  private static final String BLANK = "about:blank";
  private static final String HIGHLIGHT_SCRIPT = "highlight.js";

  private final JLabel title;
  private final JLabel info;
  private final JPanel infoPanel;
  /** Only visible if there is no embedded browser; otherwise this is part of the context menu. */
  private final JButton openButton;
  private final ButtonGroup viewGroup = new ButtonGroup();
  private final JToggleButton beforeButton;
  private final JToggleButton afterButton;
  private final JToggleButton reportButton;
  private final String highlightScript;

  private final transient NoFocusHandler focusHandler = new NoFocusHandler();
  private final transient Preferences preferences = Preferences.userNodeForPackage(BrowserPanel.class);
  /** The page in the original size is too large for the space beside of the editor. */
  private final transient ZoomSetting pageZoom = new ZoomSetting(preferences, "page", 60);
  private final transient ZoomSetting reportZoom = new ZoomSetting(preferences, "report", 100);
  /** Used by the threads of the browser also. */
  private transient volatile double zoomLevel = pageZoom.getLevel();
  private transient CefApp cefApp;
  private transient CefClient client;
  private transient CefBrowser browser;
  private transient PageLocation location;
  private transient PageLocation before;
  private transient PageLocation after;
  private transient PageLocation report;
  private String command = "";
  /** Set if the report is visible; used by the threads of the browser also. */
  private transient volatile PageLocation visibleReport;

  /**
   * The constructor.
   */
  public BrowserPanel() {
    super(new BorderLayout());
    highlightScript = loadHighlightScript();

    title = new JLabel("No page");
    openButton = new JButton("Open in browser");
    openButton.setToolTipText("Open this page with the default browser of the system");
    openButton.setEnabled(false);
    openButton.setVisible(false);
    openButton.addActionListener(anEvent -> openExternal());

    beforeButton = createViewButton("Before", "Show the page before the selected command");
    afterButton = createViewButton("After", "Show the page after the selected command");
    reportButton = createViewButton("Report", "Show the report of the last run");
    afterButton.setSelected(true);
    final JPanel tmpViews = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
    tmpViews.add(beforeButton);
    tmpViews.add(afterButton);

    final JPanel tmpHeader = new JPanel(new BorderLayout(8, 4));
    tmpHeader.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
    title.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
    tmpHeader.add(focusHandler.getRelay(), BorderLayout.LINE_START);
    tmpHeader.add(tmpViews, BorderLayout.CENTER);
    tmpHeader.add(title, BorderLayout.PAGE_END);
    tmpHeader.add(reportButton, BorderLayout.LINE_END);
    add(tmpHeader, BorderLayout.PAGE_START);

    final MouseAdapter tmpMenuListener = new MouseAdapter() {
      @Override
      public void mousePressed(final MouseEvent anEvent) {
        mouseReleased(anEvent);
      }

      @Override
      public void mouseReleased(final MouseEvent anEvent) {
        if (anEvent.isPopupTrigger()) {
          showMenu(anEvent.getComponent(), anEvent.getX(), anEvent.getY(), "");
        }
      }
    };
    tmpHeader.addMouseListener(tmpMenuListener);
    title.addMouseListener(tmpMenuListener);

    info = new JLabel("", SwingConstants.CENTER);
    infoPanel = new JPanel(new GridBagLayout());
    final GridBagConstraints tmpConstraints = new GridBagConstraints();
    tmpConstraints.gridx = 0;
    tmpConstraints.insets = new Insets(4, 4, 4, 4);
    infoPanel.add(info, tmpConstraints);
    infoPanel.add(openButton, tmpConstraints);
    add(infoPanel, BorderLayout.CENTER);
    setInfo("Starting the browser component...");
  }

  /**
   * Starts the browser in the background.
   *
   * @param anInstallDir the directory for the Chromium binaries
   */
  public void start(final File anInstallDir) {
    final Thread tmpThread = new Thread(() -> {
      try {
        final CefAppBuilder tmpBuilder = new CefAppBuilder();
        tmpBuilder.setInstallDir(anInstallDir);
        tmpBuilder.getCefSettings().windowless_rendering_enabled = false;
        tmpBuilder.setProgressHandler(this::showProgress);
        final CefApp tmpCefApp = tmpBuilder.build();
        SwingUtilities.invokeLater(() -> createBrowser(tmpCefApp));
      } catch (final InterruptedException e) {
        Thread.currentThread().interrupt();
      } catch (final Exception | LinkageError e) {
        LOG.error("Can't start the browser component.", e);
        SwingUtilities.invokeLater(() -> {
          setInfo("The browser component is not available (" + e.getMessage()
              + "). Use the browser of the system to see the pages.");
          openButton.setVisible(true);
        });
      }
    }, "wetator-ide browser");
    tmpThread.setDaemon(true);
    tmpThread.start();
  }

  private void showProgress(final EnumProgress aState, final float aPercent) {
    final String tmpPercent = aPercent == EnumProgress.NO_ESTIMATION ? "" : " " + (int) aPercent + "%";
    final String tmpText = aState == EnumProgress.DOWNLOADING
        ? "Downloading the browser component (only once)..." + tmpPercent
        : "Starting the browser component (" + aState.name().toLowerCase(Locale.ROOT) + ")..." + tmpPercent;
    SwingUtilities.invokeLater(() -> setInfo(tmpText));
  }

  private void createBrowser(final CefApp aCefApp) {
    cefApp = aCefApp;
    client = aCefApp.createClient();
    client.addFocusHandler(focusHandler);
    client.addLoadHandler(new CefLoadHandlerAdapter() {
      @Override
      public void onLoadStart(final CefBrowser aBrowser, final CefFrame aFrame, final TransitionType aTransitionType) {
        // Chromium stores the zoom per host; the setting done before might be the one for the previous page
        if (aFrame.isMain()) {
          aBrowser.setZoomLevel(zoomLevel);
        }
      }

      @Override
      public void onLoadEnd(final CefBrowser aBrowser, final CefFrame aFrame, final int aStatusCode) {
        if (aFrame.isMain()) {
          aFrame.executeJavaScript(highlightScript, HIGHLIGHT_SCRIPT, 0);
        }
      }
    });
    client.addContextMenuHandler(new CefContextMenuHandlerAdapter() {
      @Override
      public void onBeforeContextMenu(final CefBrowser aBrowser, final CefFrame aFrame,
          final CefContextMenuParams aParams, final CefMenuModel aModel) {
        // Without entries the browser shows no menu. This one needs the focus and most of the entries (e.g. back or
        // reload) are not useful here.
        aModel.clear();
        // the parameters are only valid during this call
        final int tmpX = aParams.getXCoord();
        final int tmpY = aParams.getYCoord();
        final String tmpSelection = aParams.getSelectionText();
        SwingUtilities.invokeLater(() -> showMenu(aBrowser.getUIComponent(), tmpX, tmpY, tmpSelection));
      }
    });
    // this is only a picture of the page; don't leave it (but allow to jump inside of the report)
    client.addRequestHandler(new CefRequestHandlerAdapter() {
      @Override
      public boolean onBeforeBrowse(final CefBrowser aBrowser, final CefFrame aFrame, final CefRequest aRequest,
          final boolean aUserGesture, final boolean aRedirect) {
        return aUserGesture && !isReport(PageLocation.fromUrl(aRequest.getURL()));
      }
    });
    client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter() {
      @Override
      public boolean onBeforePopup(final CefBrowser aBrowser, final CefFrame aFrame, final String aTargetUrl,
          final String aTargetFrameName) {
        // the report has links to the stored pages
        final PageLocation tmpTarget = visibleReport == null ? null : PageLocation.fromUrl(aTargetUrl);
        if (tmpTarget != null && tmpTarget.getFile().isFile()) {
          SwingUtilities.invokeLater(() -> showPages(null, tmpTarget, "the command (" + tmpTarget.getFile().getName() + ")"));
        }
        return true;
      }
    });

    browser = client.createBrowser(location == null ? BLANK : location.toUrl(), false, false);
    focusHandler.install(browser.getUIComponent());
    remove(infoPanel);
    add(browser.getUIComponent(), BorderLayout.CENTER);
    revalidate();
    repaint();
  }

  private void showMenu(final Component aComponent, final int anX, final int anY, final String aSelection) {
    if (!aComponent.isShowing()) {
      return;
    }
    final JPopupMenu tmpMenu = new JPopupMenu();
    final ZoomSetting tmpZoom = getZoom();
    for (final int tmpPercent : ZoomSetting.PERCENTS) {
      final JMenuItem tmpItem = new JRadioButtonMenuItem("Zoom " + tmpPercent + "%",
          tmpPercent == tmpZoom.getPercent());
      tmpItem.addActionListener(anEvent -> {
        tmpZoom.setPercent(tmpPercent);
        updateZoom();
      });
      tmpMenu.add(tmpItem);
    }
    tmpMenu.addSeparator();

    final JMenuItem tmpCopy = new JMenuItem("Copy");
    tmpCopy.setEnabled(!StringUtils.isEmpty(aSelection));
    tmpCopy.addActionListener(
        anEvent -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(aSelection), null));
    tmpMenu.add(tmpCopy);
    final JMenuItem tmpOpen = new JMenuItem(openButton.getText());
    tmpOpen.setEnabled(openButton.isEnabled());
    tmpOpen.addActionListener(anEvent -> openExternal());
    tmpMenu.add(tmpOpen);
    tmpMenu.show(aComponent, anX, anY);
  }

  /**
   * The report is made for reading; therefore it has a zoom of its own.
   */
  private ZoomSetting getZoom() {
    return reportButton.isSelected() ? reportZoom : pageZoom;
  }

  private void updateZoom() {
    zoomLevel = getZoom().getLevel();
    if (browser != null) {
      browser.setZoomLevel(zoomLevel);
    }
  }

  private boolean isReport(final PageLocation aLocation) {
    return aLocation != null && aLocation.equals(visibleReport);
  }

  /**
   * Removes everything.
   */
  public void clear() {
    before = null;
    after = null;
    report = null;
    show(afterButton);
  }

  /**
   * Shows the page after a command. If the user has selected the page before the command the selection stays.
   *
   * @param aBefore the page before the command or null
   * @param anAfter the page after the command or null
   * @param aCommand the description of the command
   */
  public void showPages(final PageLocation aBefore, final PageLocation anAfter, final String aCommand) {
    before = aBefore;
    after = anAfter;
    command = aCommand;
    show(beforeButton.isSelected() && before != null ? beforeButton : afterButton);
  }

  /**
   * Selects the page visible after the next call of {@link #showPages(PageLocation, PageLocation, String)}.
   *
   * @param aBeforeFlag true for the page before the command
   */
  public void preferBefore(final boolean aBeforeFlag) {
    (aBeforeFlag ? beforeButton : afterButton).setSelected(true);
  }

  /**
   * @param aReport the html file or null
   */
  public void setReport(final File aReport) {
    report = aReport == null ? null : new PageLocation(aReport, "");
    reportButton.setEnabled(report != null);
  }

  /**
   * Shows the report if there is one.
   */
  public void showReport() {
    if (report != null) {
      show(reportButton);
    }
  }

  private void show(final JToggleButton aButton) {
    aButton.setSelected(true);
    beforeButton.setEnabled(before != null);
    afterButton.setEnabled(after != null);
    reportButton.setEnabled(report != null);

    final PageLocation tmpLocation;
    final String tmpTitle;
    if (aButton == reportButton) {
      tmpLocation = report;
      tmpTitle = "Report";
    } else if (aButton == beforeButton) {
      tmpLocation = before;
      tmpTitle = "Before " + command;
    } else {
      tmpLocation = after;
      tmpTitle = "After " + command;
    }
    title.setText(tmpLocation == null ? "No page" : tmpTitle);
    title.setToolTipText(title.getText());
    openButton.setEnabled(tmpLocation != null);

    // before loading; the browser uses other threads
    visibleReport = aButton == reportButton ? report : null;
    updateZoom();
    if (Objects.equals(tmpLocation, location)) {
      return;
    }
    location = tmpLocation;
    if (browser != null) {
      browser.loadURL(location == null ? BLANK : location.toUrl());
    }
  }

  private JToggleButton createViewButton(final String aText, final String aToolTip) {
    final JToggleButton tmpButton = new JToggleButton(aText);
    tmpButton.setToolTipText(aToolTip);
    tmpButton.setEnabled(false);
    tmpButton.addActionListener(anEvent -> show(tmpButton));
    viewGroup.add(tmpButton);
    return tmpButton;
  }

  /**
   * @return the version of Chromium or null if the browser component is not running
   */
  public String getChromiumVersion() {
    final CefApp.CefVersion tmpVersion = cefApp == null ? null : cefApp.getVersion();
    return tmpVersion == null ? null : tmpVersion.getChromeVersion();
  }

  private void openExternal() {
    if (location != null) {
      openExternal(location.getFile());
    }
  }

  /**
   * Opens a file with the application of the system.
   *
   * @param aFile the file
   */
  public void openExternal(final File aFile) {
    try {
      Desktop.getDesktop().open(aFile);
    } catch (final IOException | UnsupportedOperationException | IllegalArgumentException e) {
      LOG.warn("Can't open '" + aFile + "'.", e);
      title.setText("Can't open the file: " + aFile);
    }
  }

  /**
   * Releases the native resources; has to be called at the end.
   */
  public void dispose() {
    if (browser != null) {
      focusHandler.uninstall();
      browser.setCloseAllowed();
      browser.close(true);
      browser = null;
    }
    if (client != null) {
      client.dispose();
      client = null;
    }
    if (cefApp != null) {
      cefApp.dispose();
      cefApp = null;
    }
  }

  private void setInfo(final String aText) {
    info.setText("<html><div style='width:220px;text-align:center'>" + StringEscapeUtils.escapeHtml4(aText)
        + "</div></html>");
  }

  private static String loadHighlightScript() {
    try (InputStream tmpInput = BrowserPanel.class.getResourceAsStream(HIGHLIGHT_SCRIPT)) {
      return new String(tmpInput.readAllBytes(), StandardCharsets.UTF_8);
    } catch (final IOException e) {
      LOG.error("Can't read '" + HIGHLIGHT_SCRIPT + "'.", e);
      return "";
    }
  }
}
