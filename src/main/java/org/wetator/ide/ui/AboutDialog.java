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
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.image.BaseMultiResolutionImage;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

import org.wetator.ide.theme.AppIcon;

/**
 * Information about the application.
 *
 * @author rbri
 */
public final class AboutDialog extends JDialog {

  private static final long serialVersionUID = 1L;
  private static final int ICON_SIZE = 96;

  /**
   * The constructor.
   *
   * @param anOwner the main window
   * @param aChromiumVersion the version of the embedded browser or null if it is not running
   */
  public AboutDialog(final Frame anOwner, final String aChromiumVersion) {
    super(anOwner, "About Wetator IDE", true);

    final JPanel tmpContent = new JPanel(new BorderLayout(24, 16));
    tmpContent.setBorder(BorderFactory.createEmptyBorder(20, 20, 14, 20));

    // the second image is used for high resolution screens
    final JLabel tmpIcon = new JLabel(new ImageIcon(
        new BaseMultiResolutionImage(AppIcon.createImage(ICON_SIZE), AppIcon.createImage(2 * ICON_SIZE))));
    tmpIcon.setVerticalAlignment(SwingConstants.TOP);
    tmpContent.add(tmpIcon, BorderLayout.LINE_START);
    tmpContent.add(createText(aChromiumVersion), BorderLayout.CENTER);

    final JButton tmpCopy = new JButton("Copy details");
    tmpCopy.setToolTipText("Copy the versions to the clipboard; e.g. for a support request");
    tmpCopy.addActionListener(anEvent -> Toolkit.getDefaultToolkit().getSystemClipboard()
        .setContents(new StringSelection(IdeVersion.getDetails(aChromiumVersion)), null));
    final JButton tmpClose = new JButton("Close");
    tmpClose.addActionListener(anEvent -> dispose());
    final JPanel tmpButtons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
    tmpButtons.add(tmpCopy);
    tmpButtons.add(tmpClose);
    tmpContent.add(tmpButtons, BorderLayout.PAGE_END);

    setContentPane(tmpContent);
    getRootPane().setDefaultButton(tmpClose);
    getRootPane().registerKeyboardAction(anEvent -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
        JComponent.WHEN_IN_FOCUSED_WINDOW);
    setResizable(false);
    pack();
    setLocationRelativeTo(anOwner);
  }

  private static JPanel createText(final String aChromiumVersion) {
    final JPanel tmpPanel = new JPanel();
    tmpPanel.setLayout(new BoxLayout(tmpPanel, BoxLayout.PAGE_AXIS));

    final JLabel tmpTitle = new JLabel("Wetator IDE");
    tmpTitle.setFont(tmpTitle.getFont().deriveFont(Font.BOLD, tmpTitle.getFont().getSize2D() * 1.7f));
    addLeft(tmpPanel, tmpTitle);
    addLeft(tmpPanel, new JLabel("Version " + IdeVersion.getVersion()));
    tmpPanel.add(Box.createVerticalStrut(12));
    addLeft(tmpPanel, new JLabel("Editor and runner for Wetator tests"));
    addLeft(tmpPanel, new JLabel("Copyright (c) 2008-2026 wetator.org"));
    addLeft(tmpPanel, new JLabel("Licensed under the Apache License, Version 2.0"));
    tmpPanel.add(Box.createVerticalStrut(12));

    final JPanel tmpParts = new JPanel(new GridBagLayout());
    final GridBagConstraints tmpConstraints = new GridBagConstraints();
    tmpConstraints.anchor = GridBagConstraints.LINE_START;
    tmpConstraints.gridy = 0;
    for (final Map.Entry<String, String> tmpEntry : IdeVersion.getParts(aChromiumVersion).entrySet()) {
      tmpConstraints.gridx = 0;
      tmpConstraints.weightx = 0;
      tmpConstraints.insets = new Insets(1, 0, 1, 16);
      final JLabel tmpName = new JLabel(tmpEntry.getKey());
      tmpName.setEnabled(false);
      tmpParts.add(tmpName, tmpConstraints);
      tmpConstraints.gridx = 1;
      tmpConstraints.weightx = 1;
      tmpConstraints.insets = new Insets(1, 0, 1, 0);
      tmpParts.add(new JLabel(tmpEntry.getValue()), tmpConstraints);
      tmpConstraints.gridy++;
    }
    addLeft(tmpPanel, tmpParts);
    return tmpPanel;
  }

  private static void addLeft(final JPanel aPanel, final JComponent aComponent) {
    aComponent.setAlignmentX(LEFT_ALIGNMENT);
    aPanel.add(aComponent);
  }
}
