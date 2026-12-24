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
 * A changed file inside the working tree.
 *
 * @author rbri
 */
public final class GitChange {

  /**
   * The different kinds of changes.
   */
  public enum Kind {
    /** The file is new and not under version control. */
    UNTRACKED("New"),
    /** The file was added to the index. */
    ADDED("Added"),
    /** The content was changed. */
    MODIFIED("Modified"),
    /** The file was deleted. */
    DELETED("Deleted"),
    /** The file was renamed. */
    RENAMED("Renamed"),
    /** The file has unresolved merge conflicts. */
    CONFLICT("Conflict");

    private final String label;

    Kind(final String aLabel) {
      label = aLabel;
    }

    /**
     * @return the text shown to the user
     */
    public String getLabel() {
      return label;
    }
  }

  private final Kind kind;
  private final String path;
  private final String originalPath;
  private final boolean removalStaged;

  /**
   * The constructor.
   *
   * @param aKind the kind
   * @param aPath the path relative to the root of the repository
   * @param anOriginalPath the old path of a renamed file or null
   * @param aRemovalStagedFlag true if the deleted file (or the old path of a renamed one) is already gone from the
   *        index
   */
  public GitChange(final Kind aKind, final String aPath, final String anOriginalPath,
      final boolean aRemovalStagedFlag) {
    kind = aKind;
    path = aPath;
    originalPath = anOriginalPath;
    removalStaged = aRemovalStagedFlag;
  }

  /**
   * @return the kind
   */
  public Kind getKind() {
    return kind;
  }

  /**
   * @return the path relative to the root of the repository
   */
  public String getPath() {
    return path;
  }

  /**
   * @return the old path of a renamed file or null
   */
  public String getOriginalPath() {
    return originalPath;
  }

  /**
   * @return true if the deleted file (or the old path of a renamed one) is already gone from the index
   */
  public boolean isRemovalStaged() {
    return removalStaged;
  }
}
