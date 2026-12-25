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

import java.awt.AWTEvent;
import java.awt.Canvas;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;

import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;

import org.cef.browser.CefBrowser;
import org.cef.handler.CefFocusHandlerAdapter;

/**
 * Prevents the embedded browser from taking the keyboard.<br>
 * The browser consists of native windows and takes the focus e.g. if a page is loaded. Swing is not aware of this; the
 * editor looks like having the focus (therefore a click does not help) but all the keys are sent to the browser. The
 * browser is only used to show pages; the mouse is sufficient for this.
 *
 * There are three ways to get the keyboard back:
 * <ul>
 * <li>The browser asks for the focus. The request is rejected, but the outer window of the browser might already have
 * the focus at this time.</li>
 * <li>The browser informs about the focus (e.g. after a click into the page).</li>
 * <li>The user clicks somewhere in the ide. This works without any support from the browser.</li>
 * </ul>
 *
 * @author rbri
 */
final class NoFocusHandler extends CefFocusHandlerAdapter {

  private final AWTEventListener mouseListener = this::mousePressed;
  private final Canvas relay = new Canvas();
  private Component browserComponent;

  /**
   * The constructor.
   */
  NoFocusHandler() {
    relay.setPreferredSize(new Dimension(1, 1));
    relay.addFocusListener(new FocusAdapter() {
      @Override
      public void focusGained(final FocusEvent anEvent) {
        relayFocus(anEvent);
      }
    });
  }

  /**
   * The focus of the operating system only follows if the focus moves from one native component to another one. A
   * request for the component that already has the focus (from the point of view of Swing) is ignored, and to clear the
   * focus owner before confuses the focus handling of java on windows. Therefore the focus takes a detour using this
   * (nearly invisible) native component.
   *
   * @return the component; has to be part of the same window as the browser
   */
  Component getRelay() {
    return relay;
  }

  /**
   * Has to be called before the component is shown.
   *
   * @param aComponent the component of the browser
   */
  void install(final Component aComponent) {
    browserComponent = aComponent;
    disableFocus(aComponent);
    Toolkit.getDefaultToolkit().addAWTEventListener(mouseListener, AWTEvent.MOUSE_EVENT_MASK);
  }

  /**
   * Has to be called at the end.
   */
  void uninstall() {
    Toolkit.getDefaultToolkit().removeAWTEventListener(mouseListener);
  }

  private static void disableFocus(final Component aComponent) {
    aComponent.setFocusable(false);
    if (aComponent instanceof Container) {
      for (final Component tmpChild : ((Container) aComponent).getComponents()) {
        disableFocus(tmpChild);
      }
    }
  }

  @Override
  public boolean onSetFocus(final CefBrowser aBrowser, final FocusSource aSource) {
    if (aSource == FocusSource.FOCUS_SOURCE_SYSTEM) {
      // the outer window has the focus already and likes to forward it
      SwingUtilities.invokeLater(this::restoreFocus);
    }
    // true means cancel
    return true;
  }

  @Override
  public void onGotFocus(final CefBrowser aBrowser) {
    SwingUtilities.invokeLater(() -> {
      // swing is not aware of a click into the page; an open menu would stay
      MenuSelectionManager.defaultManager().clearSelectedPath();
      restoreFocus();
    });
  }

  private void mousePressed(final AWTEvent anEvent) {
    if (anEvent.getID() == MouseEvent.MOUSE_PRESSED
        && getWindow((Component) anEvent.getSource()) == getWindow(browserComponent)) {
      // the clicked component has to be the first one to request the focus
      SwingUtilities.invokeLater(() -> {
        // don't close a menu opened by this click
        if (MenuSelectionManager.defaultManager().getSelectedPath().length == 0) {
          restoreFocus();
        }
      });
    }
  }

  private void restoreFocus() {
    // if there is no active window the user works with a different application; don't disturb
    if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() == getWindow(browserComponent)) {
      relay.requestFocus();
    }
  }

  private void relayFocus(final FocusEvent anEvent) {
    // Only this one is reliable. As long as there are pending requests (e.g. after a click) the focus manager still
    // returns the component that had the focus before.
    final Component tmpPreviousOwner = anEvent.getOppositeComponent();
    if (anEvent.getCause() == FocusEvent.Cause.TRAVERSAL_BACKWARD) {
      relay.transferFocusBackward();
    } else if (anEvent.getCause() == FocusEvent.Cause.TRAVERSAL_FORWARD || tmpPreviousOwner == null) {
      relay.transferFocus();
    } else {
      tmpPreviousOwner.requestFocus();
    }
  }

  private static Window getWindow(final Component aComponent) {
    return aComponent instanceof Window ? (Window) aComponent : SwingUtilities.getWindowAncestor(aComponent);
  }
}
