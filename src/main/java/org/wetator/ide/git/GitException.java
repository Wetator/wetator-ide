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


package org.wetator.ide.git;

/**
 * Signals a failed git command; the message contains the output of git.
 *
 * @author rbri
 */
public final class GitException extends Exception {

  private static final long serialVersionUID = 1L;

  /**
   * The constructor.
   *
   * @param aMessage the message
   */
  public GitException(final String aMessage) {
    super(aMessage);
  }

  /**
   * The constructor.
   *
   * @param aMessage the message
   * @param aCause the cause
   */
  public GitException(final String aMessage, final Throwable aCause) {
    super(aMessage, aCause);
  }
}
