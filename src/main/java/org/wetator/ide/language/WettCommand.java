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

import java.util.Collections;
import java.util.List;

/**
 * A single command, disabled command or comment read from a wett file. In contrast to the
 * {@link org.wetator.core.Command} of the engine this knows the exact position inside the text.
 *
 * @author rbri
 */
public final class WettCommand {

  private final WettParameter name;
  private final List<WettParameter> parameters;
  private final boolean disabled;
  private final int firstLine;
  private final int lastLine;

  /**
   * The constructor.
   *
   * @param aName the name as written in the file
   * @param aParameters the parameters
   * @param aDisabledFlag true if this is a comment or a disabled command
   * @param aFirstLine the first line (starting with 1)
   * @param aLastLine the last line (starting with 1)
   */
  public WettCommand(final WettParameter aName, final List<WettParameter> aParameters, final boolean aDisabledFlag,
      final int aFirstLine, final int aLastLine) {
    name = aName;
    parameters = Collections.unmodifiableList(aParameters);
    disabled = aDisabledFlag;
    firstLine = aFirstLine;
    lastLine = aLastLine;
  }

  /**
   * @return the normalized name; the same way the engine does it ('Open Url' becomes 'open-url')
   */
  public String getName() {
    return WettParser.normalizeCommandName(name.getText());
  }

  /**
   * @return the name as written together with the position
   */
  public WettParameter getNamePart() {
    return name;
  }

  /**
   * @return the parameters
   */
  public List<WettParameter> getParameters() {
    return parameters;
  }

  /**
   * @return true if this is a comment or a disabled command
   */
  public boolean isDisabled() {
    return disabled;
  }

  /**
   * @return the first line (starting with 1)
   */
  public int getFirstLine() {
    return firstLine;
  }

  /**
   * @return the last line (starting with 1); this is the line number reported by the engine
   */
  public int getLastLine() {
    return lastLine;
  }
}
