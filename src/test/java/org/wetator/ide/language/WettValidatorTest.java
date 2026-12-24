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
import java.util.List;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class WettValidatorTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private final WettValidator validator = new WettValidator(CommandCatalog.createDefault());

  private void assertProblem(final String aText, final String aMessage, final boolean anErrorFlag) {
    final List<WettProblem> tmpProblems = validator.validate(aText, folder.getRoot());
    Assert.assertEquals(1, tmpProblems.size());
    Assert.assertEquals(aMessage, tmpProblems.get(0).getMessage());
    Assert.assertEquals(anErrorFlag, tmpProblems.get(0).isError());
  }

  private void assertValid(final String aText) {
    for (final WettProblem tmpProblem : validator.validate(aText, folder.getRoot())) {
      Assert.fail(tmpProblem.getLine() + ": " + tmpProblem.getMessage());
    }
  }

  @Test
  public void valid() {
    assertValid("open-url || /\nset || || value\nset || name\nassert-set || name\nassert-content || a || 10\n"
        + "assert-content || a || ${wait}\n#unknown || a\nclose-window\n");
  }

  @Test
  public void problems() {
    assertProblem("clik-on || a", "Unknown command 'clik-on'.", true);
    assertProblem("click-on", "The command 'click-on' requires the parameter 'wpath'.", true);
    assertProblem("assert-title || a || ten", "The parameter 'timeout' has to be a number.", true);
    assertProblem("click-on || a || b", "The command 'click-on' does not use this parameter.", false);
    assertProblem("use-module || missing.wett", "The module 'missing.wett' does not exist.", true);
  }

  @Test
  public void module() throws Exception {
    folder.newFile("login.wett");
    assertValid("use-module || login.wett || a, b\nuse-module || ${dir}/x.wett");
  }

  @Test
  public void configurationLookup() throws Exception {
    final File tmpConfig = ConfigurationLocator.create(folder.getRoot(), "http://localhost");
    final File tmpScript = new File(folder.newFolder("a", "b"), "x.wett");
    Assert.assertEquals(tmpConfig, ConfigurationLocator.find(tmpScript, folder.getRoot()));
    Assert.assertNull(ConfigurationLocator.find(tmpScript, null));
    Assert.assertNotNull(CommandCatalog.load(tmpConfig).getCommand("wait"));
  }
}
