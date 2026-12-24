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
import java.awt.Desktop;
import java.awt.GridBagLayout;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.apache.commons.text.StringEscapeUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.handler.CefRequestHandlerAdapter;
import org.cef.network.CefRequest;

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
  private final JButton openButton;
  private final String highlightScript;

  private transient CefApp cefApp;
  private transient CefClient client;
  private transient CefBrowser browser;
  private transient PageLocation location;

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
    openButton.addActionListener(anEvent -> openExternal());

    final JPanel tmpHeader = new JPanel(new BorderLayout(8, 0));
    tmpHeader.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
    tmpHeader.add(title, BorderLayout.CENTER);
    tmpHeader.add(openButton, BorderLayout.LINE_END);
    add(tmpHeader, BorderLayout.PAGE_START);

    info = new JLabel("", SwingConstants.CENTER);
    infoPanel = new JPanel(new GridBagLayout());
    infoPanel.add(info);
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
        SwingUtilities.invokeLater(() -> setInfo("The browser component is not available (" + e.getMessage()
            + "). Use 'Open in browser' to see the pages."));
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
    client.addLoadHandler(new CefLoadHandlerAdapter() {
      @Override
      public void onLoadEnd(final CefBrowser aBrowser, final CefFrame aFrame, final int aStatusCode) {
        if (aFrame.isMain()) {
          aFrame.executeJavaScript(highlightScript, HIGHLIGHT_SCRIPT, 0);
        }
      }
    });
    // this is only a picture of the page; don't leave it
    client.addRequestHandler(new CefRequestHandlerAdapter() {
      @Override
      public boolean onBeforeBrowse(final CefBrowser aBrowser, final CefFrame aFrame, final CefRequest aRequest,
          final boolean aUserGesture, final boolean aRedirect) {
        return aUserGesture;
      }
    });
    client.addLifeSpanHandler(new CefLifeSpanHandlerAdapter() {
      @Override
      public boolean onBeforePopup(final CefBrowser aBrowser, final CefFrame aFrame, final String aTargetUrl,
          final String aTargetFrameName) {
        return true;
      }
    });

    browser = client.createBrowser(location == null ? BLANK : location.toUrl(), false, false);
    remove(infoPanel);
    add(browser.getUIComponent(), BorderLayout.CENTER);
    revalidate();
    repaint();
  }

  /**
   * Shows a page.
   *
   * @param aLocation the page or null
   * @param aTitle the title
   */
  public void showPage(final PageLocation aLocation, final String aTitle) {
    title.setText(aLocation == null ? "No page" : aTitle);
    openButton.setEnabled(aLocation != null);
    if (aLocation == null ? location == null : aLocation.equals(location)) {
      return;
    }
    location = aLocation;
    if (browser != null) {
      browser.loadURL(aLocation == null ? BLANK : aLocation.toUrl());
    }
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
