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
import java.util.List;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.wetator.core.WetatorConfiguration;

/**
 * All the errors are checked against the engine also.
 *
 * @author rbri
 */
public class ConfigValidatorTest {

  private static final String BASE_URL = "wetator.baseUrl = http://localhost\n";

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private boolean isAcceptedByEngine(final String aText) throws IOException {
    final File tmpFile = new File(folder.getRoot(), "wetator.config");
    Files.write(tmpFile.toPath(), aText.getBytes(StandardCharsets.ISO_8859_1));
    try {
      new WetatorConfiguration(tmpFile, null, null);
      return true;
    } catch (final RuntimeException e) {
      return false;
    }
  }

  private void assertProblem(final String aText, final boolean anErrorFlag, final String aMessagePart)
      throws IOException {
    final List<WettProblem> tmpProblems = new ConfigValidator(folder.getRoot(), false).validate(aText);
    Assert.assertEquals(aText, 1, tmpProblems.size());
    final WettProblem tmpProblem = tmpProblems.get(0);
    Assert.assertTrue(tmpProblem.getMessage(), tmpProblem.getMessage().contains(aMessagePart));
    Assert.assertEquals(tmpProblem.getMessage(), anErrorFlag, tmpProblem.isError());
    Assert.assertTrue(tmpProblem.getEndOffset() <= aText.length());
  }

  private void assertError(final String aText, final String aMessagePart) throws IOException {
    assertProblem(aText, true, aMessagePart);
    Assert.assertFalse("Accepted by the engine: " + aText, isAcceptedByEngine(aText));
  }

  private void assertWarning(final String aText, final String aMessagePart) throws IOException {
    assertProblem(aText, false, aMessagePart);
    Assert.assertTrue("Not accepted by the engine: " + aText, isAcceptedByEngine(aText));
  }

  private void assertValid(final String aText) throws IOException {
    for (final WettProblem tmpProblem : new ConfigValidator(folder.getRoot(), false).validate(aText)) {
      Assert.fail(tmpProblem.getLine() + ": " + tmpProblem.getMessage());
    }
    Assert.assertTrue(isAcceptedByEngine(aText));
  }

  @Test
  public void valid() throws Exception {
    folder.newFile("filter.cfg");
    folder.newFile("a b.xsl");
    assertValid(BASE_URL + "wetator.browser = Firefox, firefox_esr,CHROME, Edge\nwetator.jsTimeout=2\n"
        + "wetator.distinctOutput = TRUE\nwetator.jsJobFilterFile = filter.cfg\nwetator.xslTemplates = a b.xsl, \n"
        + "wetator.commandSets = org.wetator.commandset.IncubatorCommandSet\nwetator.retrospect = -1\n"
        + "wetator.uploadMimeType.doc=application/msword\nwetator.scripter.excel.locale=de\n$user = a \n$$pass=\\ b\n"
        + "wetator.proxyHost = proxy\nwetator.proxyPort = 80\nwetator.jsDebugger =\n");
  }

  @Test
  public void sample() throws Exception {
    assertValid(new String(Files.readAllBytes(new File("samples/wetator_testform/wetator.config").toPath()),
        StandardCharsets.ISO_8859_1).replace("\r\n", "\n"));
  }

  @Test
  public void errors() throws Exception {
    assertError("wetator.browser = Edge\n", "'wetator.baseUrl' is missing");
    assertError("wetator.baseUrl =\n", "required");
    assertError(BASE_URL + "wetator.jsTimeout = 2 ", "Remove the blanks");
    assertError(BASE_URL + "wetator.jsTimeout = 0", "at least 1");
    assertError(BASE_URL + "wetator.httpTimeout = ten", "not a valid number");
    assertError(BASE_URL + "wetator.proxyHost = proxy", "'wetator.proxyPort' is required");
    assertError(BASE_URL + "wetator.xslTemplates = missing.xsl", "'missing.xsl' does not exist");
    assertError(BASE_URL + "wetator.jsJobFilterFile = missing.cfg", "'missing.cfg' does not exist");
    assertError(BASE_URL + "wetator.uploadMimeType = text/plain", "extension is missing");
    assertError(BASE_URL + "wetator.outputDir = C:\\users\\me", "malformed");
  }

  @Test
  public void typingSpeed() throws Exception {
    // the engine accepts this but fails later on
    assertProblem(BASE_URL + "wetator.typingSpeed = 59", true, "at least 60");
  }

  @Test
  public void warnings() throws Exception {
    assertWarning(BASE_URL + "wetator.typingspeed = 200", "Did you mean 'wetator.typingSpeed'?");
    assertWarning(BASE_URL + "browser = Edge", "Did you mean 'wetator.browser'?");
    assertWarning(BASE_URL + "wetator.outputDirs = a", "Did you mean 'wetator.outputDir'?");
    assertWarning(BASE_URL + "wetator.somethingElse = a", "Unknown property");
    assertWarning(BASE_URL + "wetator.browser = Edge, Opera", "'Opera' is unknown");
    assertWarning(BASE_URL + "wetator.distinctOutput = true ", "Only 'true' and 'false'");
    assertWarning(BASE_URL + "wetator.jsDebugger = off", "Any value enables this");
    assertWarning(BASE_URL + "wetator.outputDir = logs\\test", "backslash");
    assertWarning(BASE_URL + "wetator.acceptLanguage = de ", "blanks at the end");
    assertWarning(BASE_URL + "wetator.browser = Edge\nwetator.browser = Chrome", "defined again in line 3");
    assertWarning(BASE_URL + "wetator.db.connections = a\nwetator.db.a.url = x", "'wetator.db.a.driver' is missing");
  }

  @Test
  public void ownCommandSet() {
    final List<WettProblem> tmpProblems = new ConfigValidator(folder.getRoot(), false)
        .validate(BASE_URL + "wetator.commandSets = my.CommandSet\nmy.property = 1");
    // only the class is reported
    Assert.assertEquals(1, tmpProblems.size());
    Assert.assertTrue(tmpProblems.get(0).getMessage().contains("my.CommandSet"));
  }

  @Test
  public void variablesFile() throws Exception {
    final ConfigValidator tmpValidator = new ConfigValidator(folder.getRoot(), true);
    Assert.assertTrue(tmpValidator.validate("$a = 1\n$$b = 2").isEmpty());
    Assert.assertEquals(1, tmpValidator.validate("a = 1").size());

    final File tmpConfig = ConfigurationLocator.create(folder.getRoot(), "http://localhost");
    Files.write(ConfigurationLocator.getVariablesFile(tmpConfig).toPath(), List.of("$user = a", "$$pass = b"));
    Assert.assertEquals("[pass, user]", CommandCatalog.load(tmpConfig).getVariables().toString());
  }
}
