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

import java.util.List;

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class WettParserTest {

  @Test
  public void parameters() {
    final String tmpText = "Open Url  || /test\n\nset||name || a value";
    final List<WettCommand> tmpCommands = WettParser.parse(tmpText);

    Assert.assertEquals(2, tmpCommands.size());
    Assert.assertEquals("open-url", tmpCommands.get(0).getName());
    Assert.assertEquals("/test", tmpCommands.get(0).getParameters().get(0).getText());

    final WettCommand tmpSet = tmpCommands.get(1);
    Assert.assertEquals(3, tmpSet.getFirstLine());
    Assert.assertEquals(2, tmpSet.getParameters().size());
    final WettParameter tmpValue = tmpSet.getParameters().get(1);
    Assert.assertEquals("a value", tmpValue.getText());
    Assert.assertEquals("a value", tmpText.substring(tmpValue.getStartOffset(), tmpValue.getEndOffset()));
  }

  @Test
  public void emptyFirstParameter() {
    final WettCommand tmpCommand = WettParser.parse("set || || value").get(0);
    Assert.assertEquals("", tmpCommand.getParameters().get(0).getText());
    Assert.assertEquals("value", tmpCommand.getParameters().get(1).getText());
  }

  @Test
  public void comments() {
    final List<WettCommand> tmpCommands = WettParser.parse("# comment\n// click-on || a\n  #x");
    Assert.assertEquals(3, tmpCommands.size());
    for (final WettCommand tmpCommand : tmpCommands) {
      Assert.assertTrue(tmpCommand.isDisabled());
    }
    Assert.assertEquals("click-on", tmpCommands.get(1).getName());
  }

  @Test
  public void continuation() {
    final List<WettCommand> tmpCommands = WettParser.parse("describe || a \\\n b \\  \n c\nclick-on || d\\");
    Assert.assertEquals(2, tmpCommands.size());
    Assert.assertEquals(1, tmpCommands.get(0).getFirstLine());
    Assert.assertEquals(3, tmpCommands.get(0).getLastLine());
    Assert.assertEquals(4, tmpCommands.get(1).getFirstLine());
  }

  @Test
  public void empty() {
    Assert.assertTrue(WettParser.parse("").isEmpty());
    Assert.assertTrue(WettParser.parse("\n  \n").isEmpty());
  }
}
