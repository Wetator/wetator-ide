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
import java.io.File;
import java.io.IOException;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;

import org.apache.commons.lang3.StringUtils;
import org.wetator.ide.language.ConfigurationLocator;

/**
 * The dialogs to select or create a project. A project is a directory with a wetator.config.
 *
 * @author rbri
 */
public final class ProjectDialogs {

  private static final String DEFAULT_BASE_URL = "http://localhost:8080";
  private static final String CANCEL = "Cancel";

  private final Component parent;

  /**
   * The constructor.
   *
   * @param aParent the owner of the dialogs
   */
  public ProjectDialogs(final Component aParent) {
    parent = aParent;
  }

  /**
   * Selects an existing project. It is possible to select the directory or the configuration.
   *
   * @param aStart the directory to start with or null
   * @return the project or null if canceled
   */
  public File open(final File aStart) {
    final JFileChooser tmpChooser = new JFileChooser(aStart);
    tmpChooser.setDialogTitle("Open project - select a directory with a " + ConfigurationLocator.CONFIG_FILE_NAME);
    tmpChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
    tmpChooser.setAcceptAllFileFilterUsed(false);
    tmpChooser.setFileFilter(new FileFilter() {
      @Override
      public boolean accept(final File aFile) {
        return aFile.isDirectory() || ConfigurationLocator.CONFIG_FILE_NAME.equalsIgnoreCase(aFile.getName());
      }

      @Override
      public String getDescription() {
        return "Wetator projects (" + ConfigurationLocator.CONFIG_FILE_NAME + ")";
      }
    });
    if (tmpChooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
      return null;
    }
    final File tmpFile = tmpChooser.getSelectedFile();
    return ensureProject(tmpFile.isFile() ? tmpFile.getParentFile() : tmpFile);
  }

  /**
   * Creates a new project; the directory might exist already.
   *
   * @param aStart the directory to start with or null
   * @return the project or null if canceled
   */
  public File create(final File aStart) {
    final JFileChooser tmpChooser = new JFileChooser(aStart);
    tmpChooser.setDialogTitle("New project - select or create the directory for your tests");
    tmpChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
    if (tmpChooser.showDialog(parent, "Select") != JFileChooser.APPROVE_OPTION) {
      return null;
    }
    final File tmpDirectory = tmpChooser.getSelectedFile();
    if (ConfigurationLocator.isProject(tmpDirectory)) {
      JOptionPane.showMessageDialog(parent,
          "There is already a " + ConfigurationLocator.CONFIG_FILE_NAME + " in\n" + tmpDirectory
              + "\nThe existing project will be opened.",
          "New project", JOptionPane.INFORMATION_MESSAGE);
      return tmpDirectory;
    }
    return createConfiguration(tmpDirectory);
  }

  /**
   * If there is no configuration the user has to create one or to use the project this directory is a part of.
   *
   * @param aDirectory the directory selected by the user
   * @return the project or null if canceled
   */
  public File ensureProject(final File aDirectory) {
    final File tmpDirectory = aDirectory.getAbsoluteFile();
    if (ConfigurationLocator.isProject(tmpDirectory)) {
      return tmpDirectory;
    }
    if (!tmpDirectory.isDirectory()) {
      JOptionPane.showMessageDialog(parent, "The directory '" + tmpDirectory + "' does not exist.", "Open project",
          JOptionPane.WARNING_MESSAGE);
      return null;
    }

    final String tmpMessage = "There is no " + ConfigurationLocator.CONFIG_FILE_NAME + " in\n" + tmpDirectory;
    final String tmpCreate = "Create configuration...";
    final File tmpProject = ConfigurationLocator.findProject(tmpDirectory);
    if (tmpProject == null) {
      return ask(tmpMessage, tmpCreate, CANCEL) == 0 ? createConfiguration(tmpDirectory) : null;
    }

    final int tmpAnswer = ask(tmpMessage + "\n\nBut the directory is part of the project\n" + tmpProject,
        "Open this project", tmpCreate, CANCEL);
    if (tmpAnswer == 0) {
      return tmpProject;
    }
    return tmpAnswer == 1 ? createConfiguration(tmpDirectory) : null;
  }

  private int ask(final String aMessage, final String... anOptions) {
    return JOptionPane.showOptionDialog(parent, aMessage, "Open project", JOptionPane.DEFAULT_OPTION,
        JOptionPane.QUESTION_MESSAGE, null, anOptions, anOptions[0]);
  }

  private File createConfiguration(final File aDirectory) {
    final String tmpUrl = (String) JOptionPane.showInputDialog(parent,
        "Creates a " + ConfigurationLocator.CONFIG_FILE_NAME + " in\n" + aDirectory
            + "\n\nBase url of the application to test:",
        "New project", JOptionPane.QUESTION_MESSAGE, null, null, DEFAULT_BASE_URL);
    if (StringUtils.isBlank(tmpUrl)) {
      return null;
    }
    try {
      ConfigurationLocator.create(aDirectory, tmpUrl.trim());
      return aDirectory.getAbsoluteFile();
    } catch (final IOException e) {
      JOptionPane.showMessageDialog(parent, "Can't create the configuration.\n" + e, "New project",
          JOptionPane.ERROR_MESSAGE);
      return null;
    }
  }
}
