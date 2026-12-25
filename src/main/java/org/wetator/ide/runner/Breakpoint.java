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
import java.util.Objects;

/**
 * The runner waits before executing the command at this position.
 *
 * @author rbri
 */
public final class Breakpoint {

  private static final char SEPARATOR = ':';

  private final File file;
  private final int line;

  /**
   * The constructor.
   *
   * @param aFile the test or module
   * @param aLine the line as reported by the engine (starting with 1)
   */
  public Breakpoint(final File aFile, final int aLine) {
    // the engine uses e.g. dir/../module.wett
    file = aFile.getAbsoluteFile().toPath().normalize().toFile();
    line = aLine;
  }

  /**
   * @return the text to transfer this to the runner process
   */
  String encode() {
    return Integer.toString(line) + SEPARATOR + file.getPath();
  }

  /**
   * @param aText the text created by {@link #encode()}
   * @return the breakpoint
   */
  static Breakpoint decode(final String aText) {
    final int tmpSeparator = aText.indexOf(SEPARATOR);
    return new Breakpoint(new File(aText.substring(tmpSeparator + 1)),
        Integer.parseInt(aText.substring(0, tmpSeparator)));
  }

  @Override
  public int hashCode() {
    return Objects.hash(file, line);
  }

  @Override
  public boolean equals(final Object anObject) {
    // the rules for the file names (e.g. upper case) are the ones of the system
    return anObject instanceof Breakpoint && ((Breakpoint) anObject).line == line
        && ((Breakpoint) anObject).file.equals(file);
  }

  @Override
  public String toString() {
    return encode();
  }
}
