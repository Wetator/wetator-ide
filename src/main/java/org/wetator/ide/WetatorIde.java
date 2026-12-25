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


package org.wetator.ide;

import java.io.File;

import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.wetator.ide.theme.EditorTheme;
import org.wetator.ide.ui.MainFrame;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * The start point of the Wetator IDE.
 *
 * @author rbri
 */
public final class WetatorIde {

  /**
   * The start point.
   *
   * @param anArgsArray the project (directory) to open (optional)
   */
  public static void main(final String[] anArgsArray) {
    final File tmpFolder = anArgsArray.length > 0 ? new File(anArgsArray[0]) : null;
    final File tmpBrowserDir = new File(System.getProperty("user.home"), ".wetator-ide/jcef");

    SwingUtilities.invokeLater(() -> {
      // the embedded browser is a native window, everything else has to be in front of it
      JPopupMenu.setDefaultLightWeightPopupEnabled(false);
      ToolTipManager.sharedInstance().setLightWeightPopupEnabled(false);

      FlatLaf.registerCustomDefaultsSource(EditorTheme.RESOURCE_PACKAGE);
      FlatLightLaf.setup();
      final MainFrame tmpFrame = new MainFrame();
      tmpFrame.setVisible(true);
      tmpFrame.start(tmpFolder, tmpBrowserDir);
    });
  }

  /**
   * This class should not be instantiated.
   */
  private WetatorIde() {
    // nothing
  }
}
