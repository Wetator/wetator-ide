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

import java.io.File;

import org.junit.Assert;
import org.junit.Test;

/**
 * @author rbri
 */
public class RunnerClasspathTest {

  /**
   * Fails also if the build path of the project is not complete.
   */
  @Test
  public void complete() {
    Assert.assertNull(RunnerClasspath.describeProblem(), RunnerClasspath.describeProblem());
  }

  @Test
  public void toAbsolute() {
    final String tmpAbsolute = new File("b.jar").getAbsolutePath();
    Assert.assertEquals(new File("a").getAbsolutePath() + File.pathSeparator + tmpAbsolute,
        RunnerClasspath.toAbsolute("a" + File.pathSeparator + tmpAbsolute));
  }
}
