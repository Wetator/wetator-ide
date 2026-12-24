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
import org.wetator.ide.language.CommandCatalog;

/**
 * @author rbri
 */
public class WettCompletionProviderTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private List<String> complete(final String aText) {
    final JTextArea tmpArea = new JTextArea(aText.replace("|^|", ""));
    tmpArea.setCaretPosition(aText.indexOf("|^|"));
    final WettCompletionProvider tmpProvider = new WettCompletionProvider(CommandCatalog.createDefault(),
        folder.getRoot());
    final List<String> tmpResult = new ArrayList<>();
    for (final Completion tmpCompletion : tmpProvider.getCompletions(tmpArea)) {
      tmpResult.add(tmpCompletion.getReplacementText());
    }
    return tmpResult;
  }

  @Test
  public void commands() {
    final List<String> tmpResult = complete("open-url  || /\nassert-t|^|");
    Assert.assertEquals(1, tmpResult.size());
    // aligned with the rest of the file
    Assert.assertEquals("assert-title || ", tmpResult.get(0));
    Assert.assertEquals("wait      || ", complete("open-url  || /\nwa|^|").get(0));
    Assert.assertEquals("close-window", complete("close|^|").get(0));
    Assert.assertEquals("open-url", complete("Open U|^|").get(0).trim().split(" ")[0]);
    Assert.assertTrue(complete("# asser|^|").isEmpty());
  }

  @Test
  public void values() {
    final String tmpScript = "click-on || Save it\nset || User name || Save me\n";
    Assert.assertEquals(List.of("Save it"), complete(tmpScript + "assert-set || sav|^|"));
    Assert.assertEquals(List.of("ok"), complete("confirm-next || o|^|"));
  }

  @Test
  public void modules() throws Exception {
    folder.newFolder("modules");
    folder.newFile("modules/login.wett");
    folder.newFile("other.txt");
    Assert.assertEquals(List.of("modules/login.wett"), complete("use-module || |^|"));
  }
}
