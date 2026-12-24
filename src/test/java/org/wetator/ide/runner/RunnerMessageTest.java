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


package org.wetator.ide.runner;

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class RunnerMessageTest {

  @Test
  public void encodeDecode() {
    final String tmpValue = "C:\\new\\test\tüöä\r\nline \\";
    final String tmpLine = new RunnerMessage(RunnerMessage.Type.COMMAND_ERROR, tmpValue, null, "x").encode();
    Assert.assertEquals(-1, tmpLine.indexOf('\n'));

    final RunnerMessage tmpMessage = RunnerMessage.decode(tmpLine);
    Assert.assertEquals(RunnerMessage.Type.COMMAND_ERROR, tmpMessage.getType());
    Assert.assertEquals(tmpValue, tmpMessage.getValue(0));
    Assert.assertEquals("", tmpMessage.getValue(1));
    Assert.assertEquals("x", tmpMessage.getValue(2));
    Assert.assertEquals("", tmpMessage.getValue(3));
  }

  @Test
  public void noMessage() {
    Assert.assertNull(RunnerMessage.decode("some other output"));
  }

  @Test
  public void quote() {
    Assert.assertEquals("\"C:\\\\a b\\\\c\"", RunnerProcess.quote("C:\\a b\\c"));
  }
}
