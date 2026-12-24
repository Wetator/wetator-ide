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


package org.wetator.ide.editor;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JTextArea;

import org.fife.ui.autocomplete.Completion;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * @author rbri
 */
public class ConfigCompletionProviderTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private List<String> complete(final String aText) {
    final JTextArea tmpArea = new JTextArea(aText.replace("|^|", ""));
    tmpArea.setCaretPosition(aText.indexOf("|^|"));
    final List<String> tmpResult = new ArrayList<>();
    for (final Completion tmpCompletion : new ConfigCompletionProvider(folder.getRoot()).getCompletions(tmpArea)) {
      tmpResult.add(tmpCompletion.getReplacementText());
    }
    return tmpResult;
  }

  @Test
  public void names() {
    Assert.assertEquals(List.of("wetator.jsTimeout = "), complete("a = b\n  jstime|^|"));
    // only the name is replaced
    Assert.assertEquals(List.of("wetator.jsTimeout"), complete("wetator.jsTime|^| = 1"));
    Assert.assertTrue(complete("wetator.jsTimeout = 1\nwetator.jsTime|^|").isEmpty());
    Assert.assertTrue(complete("# wetator.jsT|^|").isEmpty());
    Assert.assertEquals(List.of("wetator.db.x.url = "), complete("wetator.db.connections = x\nwetator.db.x.ur|^|"));
  }

  @Test
  public void values() {
    Assert.assertEquals(List.of("false", "true"), complete("wetator.distinctOutput = |^|"));
    Assert.assertEquals(List.of("Edge"), complete("wetator.browser = Edg|^|, Chrome"));
    Assert.assertEquals(List.of("Edge", "Firefox"), complete("wetator.browser = Firefox_ESR, \\\n Chrome, |^|"));
    Assert.assertEquals(List.of("org.wetator.commandset.SqlCommandSet"), complete("wetator.commandSets=Sql|^|"));
  }

  @Test
  public void files() throws Exception {
    folder.newFolder("xsl");
    folder.newFile("xsl/run_report.xsl");
    folder.newFile("xsl/readme.txt");
    Assert.assertEquals(List.of("../", "xsl/"), complete("wetator.xslTemplates = |^|"));
    Assert.assertEquals(List.of("xsl/run_report.xsl"), complete("wetator.xslTemplates = xsl/|^|"));
  }
}
