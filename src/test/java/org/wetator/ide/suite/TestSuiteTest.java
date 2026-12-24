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


package org.wetator.ide.suite;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class TestSuiteTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void saveAndLoad() throws Exception {
    final File tmpFile = new File(folder.newFolder("suites"), "all.wetsuite");
    final File tmpFirst = new File(folder.getRoot(), "tests/a.wett");
    final File tmpSecond = new File(folder.getRoot(), "suites/b ü.wett");

    final TestSuite tmpSuite = new TestSuite();
    Assert.assertTrue(tmpSuite.add(tmpFirst));
    Assert.assertFalse(tmpSuite.add(tmpFirst));
    Assert.assertTrue(tmpSuite.add(tmpSecond));
    tmpSuite.getEntries().get(0).setEnabled(false);
    tmpSuite.move(0, 1);
    tmpSuite.save(tmpFile);
    Assert.assertEquals(Arrays.asList("b ü.wett", "!../tests/a.wett"),
        Files.readAllLines(tmpFile.toPath(), StandardCharsets.UTF_8));

    final TestSuite tmpLoaded = TestSuite.load(tmpFile);
    Assert.assertEquals(2, tmpLoaded.getEntries().size());
    Assert.assertEquals(Arrays.asList(tmpSecond), tmpLoaded.getEnabledFiles());
    Assert.assertEquals(tmpFirst, tmpLoaded.getEntries().get(1).getFile());
  }
}
