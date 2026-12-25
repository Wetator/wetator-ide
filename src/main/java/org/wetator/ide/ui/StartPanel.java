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

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.image.BaseMultiResolutionImage;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.Action;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.apache.commons.lang3.StringUtils;
import org.wetator.ide.language.ConfigurationLocator;
import org.wetator.ide.theme.AppIcon;
import org.wetator.ide.theme.IdeIcon;

/**
 * The first page; visible as long as there is no project.
 *
 * @author rbri
 */
public final class StartPanel extends JPanel {

  private static final long serialVersionUID = 1L;
  private static final int ICON_SIZE = 72;
  private static final int MAX_PATH_LENGTH = 70;

  /**
   * The constructor.
   *
   * @param anOpenAction opens an existing project
   * @param aCreateAction creates a new project
   * @param aRecentProjects the projects used before
   * @param aRecentAction called to open one of the projects used before
   */
  public StartPanel(final Action anOpenAction, final Action aCreateAction, final List<File> aRecentProjects,
      final Consumer<File> aRecentAction) {
    super(new GridBagLayout());

    final JPanel tmpContent = new JPanel();
    tmpContent.setLayout(new BoxLayout(tmpContent, BoxLayout.PAGE_AXIS));

    final JLabel tmpTitle = new JLabel("Wetator IDE", new ImageIcon(
        new BaseMultiResolutionImage(AppIcon.createImage(ICON_SIZE), AppIcon.createImage(2 * ICON_SIZE))),
        SwingConstants.LEADING);
    tmpTitle.setIconTextGap(20);
    tmpTitle.setFont(tmpTitle.getFont().deriveFont(Font.BOLD, tmpTitle.getFont().getSize2D() * 2));
    addLeft(tmpContent, tmpTitle, 20);
    addLeft(tmpContent, new JLabel("A project is a directory with your tests and a "
        + ConfigurationLocator.CONFIG_FILE_NAME + "."), 4);
    addLeft(tmpContent, new JLabel("Open an existing one or create a new one to start."), 16);

    final JPanel tmpButtons = new JPanel();
    tmpButtons.setLayout(new BoxLayout(tmpButtons, BoxLayout.LINE_AXIS));
    tmpButtons.add(new JButton(anOpenAction));
    tmpButtons.add(Box.createHorizontalStrut(8));
    tmpButtons.add(new JButton(aCreateAction));
    addLeft(tmpContent, tmpButtons, 24);

    if (!aRecentProjects.isEmpty()) {
      final JLabel tmpRecent = new JLabel("Recent projects");
      tmpRecent.setFont(tmpRecent.getFont().deriveFont(Font.BOLD));
      addLeft(tmpContent, tmpRecent, 4);
      for (final File tmpProject : aRecentProjects) {
        addLeft(tmpContent, createLink(tmpProject, aRecentAction), 0);
      }
    }
    add(tmpContent);
  }

  private static JButton createLink(final File aProject, final Consumer<File> anAction) {
    final JButton tmpLink = new JButton(
        aProject.getName() + "   (" + StringUtils.abbreviateMiddle(aProject.getPath(), "...", MAX_PATH_LENGTH) + ")",
        IdeIcon.FOLDER.getSmall());
    tmpLink.setToolTipText(aProject.getPath());
    tmpLink.putClientProperty("JButton.buttonType", "borderless");
    tmpLink.setHorizontalAlignment(SwingConstants.LEADING);
    tmpLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    tmpLink.addActionListener(anEvent -> anAction.accept(aProject));
    return tmpLink;
  }

  private static void addLeft(final JPanel aPanel, final JComponent aComponent, final int aGap) {
    aComponent.setAlignmentX(Component.LEFT_ALIGNMENT);
    aPanel.add(aComponent);
    aPanel.add(Box.createVerticalStrut(aGap));
  }
}
