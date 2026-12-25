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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class ProjectFilesTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private File root;

  @Before
  public void setUp() throws Exception {
    root = folder.getRoot().getCanonicalFile();
  }

  @Test
  public void outputDirectory() throws Exception {
    Assert.assertEquals(new File(root, "logs"), outputDirectory("wetator.baseUrl = http://localhost"));
    Assert.assertEquals(new File(root, "target/out"), outputDirectory("wetator.outputDir = ./target/x/../out"));
    Assert.assertEquals(new File(root, "b"), outputDirectory("wetator.outputDir=a\r\nwetator.outputDir=b\r\n"));
    Assert.assertEquals(new File(root, "logs"), outputDirectory("# wetator.outputDir = other"));
    final File tmpAbsolute = folder.newFolder("absolute").getCanonicalFile();
    Assert.assertEquals(tmpAbsolute,
        outputDirectory("wetator.outputDir = " + tmpAbsolute.getPath().replace("\\", "\\\\")));
    Assert.assertNull(ProjectFiles.getOutputDirectory(new File(root, "missing.config")));
  }

  @Test
  public void list() throws Exception {
    write("wetator.config", "wetator.outputDir = ./build/out");
    write("b.wett", "");
    write("A.WETT", "");
    write("readme.txt", "");
    write("doc/readme.txt", "");
    write("tests/deep/c.wett", "");
    write("build/out/copy.wett", "");
    write(".hidden/d.wett", "");

    Assert.assertEquals(Arrays.asList("tests", "A.WETT", "b.wett", "wetator.config"), names(list(root)));

    // not the output directory any longer
    write("wetator.config", "wetator.outputDir = ./logs");
    Assert.assertEquals(Arrays.asList("build", "tests", "A.WETT", "b.wett", "wetator.config"), names(list(root)));
  }

  @Test
  public void nestedConfiguration() throws Exception {
    write("wetator.config", "");
    write("sub/wetator.config", "wetator.outputDir = result");
    write("sub/a.wett", "");
    write("sub/result/copy.wett", "");
    write("sub/logs/b.wett", "");

    Assert.assertEquals(Arrays.asList("logs", "a.wett", "wetator.config"), names(list(new File(root, "sub"))));
    Assert.assertEquals(Arrays.asList("b.wett", "a.wett"), names(findTests(root)));
  }

  @Test
  public void findTests() throws Exception {
    write("wetator.config", "");
    write("a.wett", "");
    write("sub/b.wett", "");
    write("logs/copy.wett", "");

    Assert.assertEquals(Arrays.asList("b.wett", "a.wett"), names(findTests(root)));
    // without duplicates
    Assert.assertEquals(Arrays.asList("a.wett", "b.wett"),
        names(findTests(new File(root, "a.wett"), new File(root, "sub"), new File(root, "sub/b.wett"))));
    Assert.assertEquals(Collections.emptyList(), findTests(new File(root, "wetator.config")));
  }

  private List<File> list(final File aDirectory) {
    return new ProjectFiles(root).list(aDirectory);
  }

  private List<File> findTests(final File... aFiles) {
    return new ProjectFiles(root).findTests(Arrays.asList(aFiles));
  }

  private static List<String> names(final List<File> aFiles) {
    return aFiles.stream().map(File::getName).collect(Collectors.toList());
  }

  private File outputDirectory(final String aContent) throws Exception {
    return ProjectFiles.getOutputDirectory(write("wetator.config", aContent));
  }

  private File write(final String aName, final String aContent) throws Exception {
    final File tmpFile = new File(root, aName);
    Files.createDirectories(tmpFile.getParentFile().toPath());
    Files.write(tmpFile.toPath(), aContent.getBytes(StandardCharsets.ISO_8859_1));
    return tmpFile;
  }
}
