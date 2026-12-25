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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.wetator.ide.language.CommandCatalog;

/**
 * @author rbri
 */
public class ScriptEditorTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void configurationEncoding() throws Exception {
    final File tmpFile = folder.newFile("wetator.config");
    Files.write(tmpFile.toPath(), "$name = Müller\r\n".getBytes(StandardCharsets.ISO_8859_1));

    final ScriptEditor tmpEditor = new ScriptEditor(tmpFile);
    tmpEditor.setCatalog(CommandCatalog.createDefault());
    Assert.assertEquals("$name = Müller\n", tmpEditor.getTextPane().getText());
    tmpEditor.getTextPane().append("$price = 5 €");
    tmpEditor.save();

    Assert.assertEquals("$name = Müller\r\n$price = 5 \\u20AC",
        new String(Files.readAllBytes(tmpFile.toPath()), StandardCharsets.ISO_8859_1).replaceAll("\r?\n", "\r\n"));
    Assert.assertFalse(tmpEditor.isDirty());
  }

  @Test
  public void breakpoints() throws Exception {
    final File tmpFile = folder.newFile("a.wett");
    Files.writeString(tmpFile.toPath(), "open-url || /\n# comment\n\nset || a \\\n|| b\nclick-on || c");
    final ScriptEditor tmpEditor = new ScriptEditor(tmpFile);

    Assert.assertTrue(toggle(tmpEditor, 1));
    Assert.assertFalse(toggle(tmpEditor, 2));
    Assert.assertFalse(toggle(tmpEditor, 3));
    // the engine reports the last line of a command
    Assert.assertTrue(toggle(tmpEditor, 4));
    Assert.assertTrue(toggle(tmpEditor, 6));
    Assert.assertEquals("[1, 5, 6]", tmpEditor.getBreakpoints().toString());
    Assert.assertTrue(toggle(tmpEditor, 5));
    Assert.assertEquals("[1, 6]", tmpEditor.getBreakpoints().toString());

    // follow the text
    tmpEditor.getTextPane().insert("# first\n", 0);
    Assert.assertEquals("[2, 7]", tmpEditor.getBreakpoints().toString());

    // still possible to remove it
    tmpEditor.getTextPane().insert("#", tmpEditor.getTextPane().getLineStartOffset(6));
    Assert.assertTrue(toggle(tmpEditor, 7));
    Assert.assertFalse(toggle(tmpEditor, 7));
    Assert.assertEquals("[2]", tmpEditor.getBreakpoints().toString());
  }

  private static boolean toggle(final ScriptEditor anEditor, final int aLine) {
    anEditor.goToLine(aLine);
    return anEditor.toggleBreakpoint();
  }

  @Test
  public void scriptEncoding() throws Exception {
    final File tmpFile = folder.newFile("a.wett");
    Files.write(tmpFile.toPath(), "set || Straße || 5 €".getBytes(StandardCharsets.UTF_8));
    final ScriptEditor tmpEditor = new ScriptEditor(tmpFile);
    tmpEditor.getTextPane().append("\n");
    tmpEditor.save();
    Assert.assertEquals("set || Straße || 5 €",
        new String(Files.readAllBytes(tmpFile.toPath()), StandardCharsets.UTF_8).trim());
  }
}
