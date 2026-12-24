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
import java.util.List;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.wetator.core.Command;
import org.wetator.scripter.WikiTextScripter;

/**
 * Makes sure the ide and the engine have the same understanding of the format.
 *
 * @author rbri
 */
public class WettParserEngineTest {

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void sameResult() throws Exception {
    final String tmpText = "# comment\n#click on || a\n\nOpen_Url || /x\nset || || v\nset||n||||v\n || late\n"
        + "assert-content || a\\\nb || 7\n\t// c\nclose-window\nset || a || b || c || d\nclick-on ||\n";
    final File tmpFile = folder.newFile("a.wett");
    Files.write(tmpFile.toPath(), tmpText.getBytes(StandardCharsets.UTF_8));

    final WikiTextScripter tmpScripter = new WikiTextScripter();
    tmpScripter.script(tmpFile);
    final List<Command> tmpExpected = tmpScripter.getCommands();
    final List<WettCommand> tmpActual = WettParser.parse(tmpText);

    Assert.assertEquals(tmpExpected.size(), tmpActual.size());
    for (int i = 0; i < tmpExpected.size(); i++) {
      final Command tmpCommand = tmpExpected.get(i);
      final WettCommand tmpWettCommand = tmpActual.get(i);
      Assert.assertEquals("line " + tmpCommand.getLineNo(), tmpCommand.getLineNo(), tmpWettCommand.getLastLine());
      Assert.assertEquals(tmpCommand.isComment(), tmpWettCommand.isDisabled());
      if (!tmpCommand.isComment()) {
        Assert.assertEquals(tmpCommand.getName(), tmpWettCommand.getName());
        Assert.assertEquals("line " + tmpCommand.getLineNo(), getValue(tmpCommand, 0), getValue(tmpWettCommand, 0));
        Assert.assertEquals(getValue(tmpCommand, 1), getValue(tmpWettCommand, 1));
        Assert.assertEquals(getValue(tmpCommand, 2), getValue(tmpWettCommand, 2));
      }
    }
  }

  private static String getValue(final Command aCommand, final int anIndex) {
    switch (anIndex) {
      case 0:
        return aCommand.getFirstParameter() == null ? null : normalize(aCommand.getFirstParameter().getValue());
      case 1:
        return aCommand.getSecondParameter() == null ? null : normalize(aCommand.getSecondParameter().getValue());
      default:
        return aCommand.getThirdParameter() == null ? null : normalize(aCommand.getThirdParameter().getValue());
    }
  }

  private static String getValue(final WettCommand aCommand, final int anIndex) {
    return anIndex < aCommand.getParameters().size() ? normalize(aCommand.getParameters().get(anIndex).getText())
        : null;
  }

  private static String normalize(final String aValue) {
    // the scripter removes the continuation marker and uses the line separator of the system
    return aValue.replaceAll("\\\\?\\r?\\n", " ");
  }
}
