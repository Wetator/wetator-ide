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


package org.wetator.ide.language;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class ConfigurationLocatorTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void createProject() throws Exception {
    // the directory does not exist
    final File tmpProject = new File(folder.getRoot(), "a/b");
    Assert.assertFalse(ConfigurationLocator.isProject(tmpProject));

    final File tmpConfig = ConfigurationLocator.create(tmpProject, "http://localhost");
    Assert.assertTrue(ConfigurationLocator.isProject(tmpProject));
    Assert.assertEquals(tmpConfig, ConfigurationLocator.find(new File(tmpProject, "x.wett"), tmpProject));
    Assert.assertTrue(new ConfigValidator(tmpProject, false)
        .validate(Files.readString(tmpConfig.toPath(), StandardCharsets.ISO_8859_1)).isEmpty());
  }

  @Test
  public void createNeverOverwrites() throws Exception {
    final File tmpConfig = ConfigurationLocator.create(folder.getRoot(), "http://localhost");
    final long tmpLength = tmpConfig.length();
    Assert.assertThrows(IOException.class, () -> ConfigurationLocator.create(folder.getRoot(), "http://other.host"));
    Assert.assertEquals(tmpLength, tmpConfig.length());
  }

  @Test
  public void findProject() throws Exception {
    final File tmpProject = folder.newFolder("project");
    final File tmpChild = folder.newFolder("project", "tests", "login");
    Assert.assertNull(ConfigurationLocator.findProject(tmpChild));

    ConfigurationLocator.create(tmpProject, "http://localhost");
    Assert.assertEquals(tmpProject, ConfigurationLocator.findProject(tmpChild));
    Assert.assertEquals(tmpProject, ConfigurationLocator.findProject(tmpProject));
    Assert.assertNull(ConfigurationLocator.findProject(folder.getRoot()));
  }
}
