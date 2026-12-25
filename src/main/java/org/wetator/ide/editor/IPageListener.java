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

/**
 * Informed if the user likes to see one of the pages of a command.
 *
 * @author rbri
 */
@FunctionalInterface
public interface IPageListener {

  /**
   * @param aLine the line (starting with 1) as it was during the run
   * @param aBeforeFlag true for the page before the command; false for the page after it
   */
  void pageSelected(int aLine, boolean aBeforeFlag);
}
