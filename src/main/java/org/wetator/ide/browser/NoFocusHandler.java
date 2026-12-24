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

import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Window;

import javax.swing.SwingUtilities;

import org.cef.browser.CefBrowser;
import org.cef.handler.CefFocusHandlerAdapter;

/**
 * Prevents the embedded browser from taking the keyboard.<br>
 * The browser is a native window and takes the focus whenever a page is loaded. Swing is not aware of this; the editor
 * looks like having the focus (therefore a click does not help) but all the keys are sent to the browser. The browser
 * is only used to show pages; the mouse is sufficient for this.
 *
 * @author rbri
 */
final class NoFocusHandler extends CefFocusHandlerAdapter {

  /**
   * Swing should not try to give the focus to the browser.
   *
   * @param aComponent the component of the browser
   */
  static void disableFocus(final Component aComponent) {
    aComponent.setFocusable(false);
    if (aComponent instanceof Container) {
      for (final Component tmpChild : ((Container) aComponent).getComponents()) {
        disableFocus(tmpChild);
      }
    }
  }

  @Override
  public boolean onSetFocus(final CefBrowser aBrowser, final FocusSource aSource) {
    // true means cancel
    return true;
  }

  @Override
  public void onGotFocus(final CefBrowser aBrowser) {
    // there is no chance to cancel this (e.g. after a click into the page)
    SwingUtilities.invokeLater(() -> giveBack(aBrowser));
  }

  private static void giveBack(final CefBrowser aBrowser) {
    final KeyboardFocusManager tmpManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
    Component tmpOwner = tmpManager.getFocusOwner();
    if (tmpOwner == null) {
      final Window tmpWindow = SwingUtilities.getWindowAncestor(aBrowser.getUIComponent());
      tmpOwner = tmpWindow == null ? null : tmpWindow.getMostRecentFocusOwner();
    }

    aBrowser.setFocus(false);
    if (tmpOwner != null) {
      // without this the request is ignored because swing still knows this component as the owner
      tmpManager.clearGlobalFocusOwner();
      tmpOwner.requestFocus();
    }
  }
}
