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

import org.fife.ui.autocomplete.BasicCompletion;
import org.fife.ui.autocomplete.CompletionProvider;

/**
 * Shows only the name but inserts a different text; e.g. the name together with the separator.
 *
 * @author rbri
 */
final class NamedCompletion extends BasicCompletion {

  private final String name;

  /**
   * The constructor.
   *
   * @param aProvider the provider
   * @param aName the name shown to the user
   * @param aReplacement the text to insert
   * @param aSummary the description
   */
  NamedCompletion(final CompletionProvider aProvider, final String aName, final String aReplacement,
      final String aSummary) {
    super(aProvider, aReplacement, null, aSummary);
    name = aName;
  }

  @Override
  public String getInputText() {
    return name;
  }

  @Override
  public String toString() {
    return name;
  }
}
