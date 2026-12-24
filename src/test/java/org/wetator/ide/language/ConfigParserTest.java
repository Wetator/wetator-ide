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

import java.io.StringReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class ConfigParserTest {

  @Test
  public void positions() {
    final String tmpText = "# comment\n\n  wetator.baseUrl = http://localhost \n$a:b";
    final List<ConfigEntry> tmpEntries = ConfigParser.parse(tmpText);
    Assert.assertEquals(2, tmpEntries.size());

    final ConfigEntry tmpEntry = tmpEntries.get(0);
    Assert.assertEquals(3, tmpEntry.getLine());
    Assert.assertEquals("wetator.baseUrl", tmpText.substring(tmpEntry.getKeyStart(), tmpEntry.getKeyEnd()));
    Assert.assertEquals("http://localhost ", tmpText.substring(tmpEntry.getValueStart(), tmpEntry.getValueEnd()));
    Assert.assertEquals("http://localhost ", tmpEntry.getValue());
    Assert.assertEquals("$a", tmpEntries.get(1).getKey());
    Assert.assertEquals(4, tmpEntries.get(1).getLine());
  }

  @Test
  public void invalidEscape() {
    Assert.assertEquals("\\users", ConfigParser.parse("a = C:\\users\\x").get(0).getInvalidEscape());
    Assert.assertNull(ConfigParser.parse("a = \\u00e4").get(0).getInvalidEscape());
  }

  @Test
  public void sameAsProperties() throws Exception {
    final String[] tmpParts = { "a", "b", "c", " ", " ", "=", ":", "\\", "\\", "\n", "\n", "#", "!", "\t", "\\n", "\\u0041",
        "\\\n", "\f" };
    final Random tmpRandom = new Random(4711);
    for (int i = 0; i < 200_000; i++) {
      final StringBuilder tmpText = new StringBuilder();
      final int tmpLength = tmpRandom.nextInt(14);
      for (int j = 0; j < tmpLength; j++) {
        tmpText.append(tmpParts[tmpRandom.nextInt(tmpParts.length)]);
      }

      final Properties tmpExpected = new Properties();
      tmpExpected.load(new StringReader(tmpText.toString()));
      final Map<String, String> tmpActual = new HashMap<>();
      for (final ConfigEntry tmpEntry : ConfigParser.parse(tmpText.toString())) {
        tmpActual.put(tmpEntry.getKey(), tmpEntry.getValue());
      }
      // a continuation marker followed by nothing up to the end of the file; without any effect
      tmpExpected.remove("");
      tmpActual.remove("");
      Assert.assertEquals("'" + tmpText.toString().replace("\n", "<nl>\n") + "'", tmpExpected, tmpActual);
    }
  }
}
