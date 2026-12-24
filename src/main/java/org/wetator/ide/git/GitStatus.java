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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.wetator.ide.git.GitChange.Kind;

/**
 * The state of the working tree.
 *
 * @author rbri
 */
public final class GitStatus {

  private static final String BRANCH_HEAD = "# branch.head ";
  private static final String BRANCH_OID = "# branch.oid ";
  private static final String BRANCH_UPSTREAM = "# branch.upstream ";
  private static final String BRANCH_AHEAD_BEHIND = "# branch.ab ";
  private static final String DETACHED = "(detached)";
  private static final String INITIAL = "(initial)";

  // the number of blank separated values in front of the path
  private static final int CHANGED_FIELDS = 8;
  private static final int RENAMED_FIELDS = 9;
  private static final int UNMERGED_FIELDS = 10;

  private String branch;
  private String upstream;
  private boolean initial;
  private int ahead;
  private int behind;
  private final List<GitChange> changes = new ArrayList<>();

  /**
   * @param anOutput the output of 'git status --porcelain=v2 --branch -z'
   * @return the status
   */
  static GitStatus parse(final String anOutput) {
    final GitStatus tmpStatus = new GitStatus();
    final String[] tmpEntries = anOutput.split("\0");
    for (int i = 0; i < tmpEntries.length; i++) {
      final String tmpEntry = tmpEntries[i];
      if (tmpEntry.startsWith(BRANCH_HEAD)) {
        final String tmpBranch = tmpEntry.substring(BRANCH_HEAD.length());
        tmpStatus.branch = DETACHED.equals(tmpBranch) ? null : tmpBranch;
      } else if (tmpEntry.startsWith(BRANCH_OID)) {
        tmpStatus.initial = INITIAL.equals(tmpEntry.substring(BRANCH_OID.length()));
      } else if (tmpEntry.startsWith(BRANCH_UPSTREAM)) {
        tmpStatus.upstream = tmpEntry.substring(BRANCH_UPSTREAM.length());
      } else if (tmpEntry.startsWith(BRANCH_AHEAD_BEHIND)) {
        final String[] tmpCounts = tmpEntry.substring(BRANCH_AHEAD_BEHIND.length()).split(" ");
        tmpStatus.ahead = Math.abs(Integer.parseInt(tmpCounts[0]));
        tmpStatus.behind = Math.abs(Integer.parseInt(tmpCounts[1]));
      } else if (tmpEntry.startsWith("1 ")) {
        tmpStatus.changes.add(new GitChange(getKind(tmpEntry.substring(2, 4)), getPath(tmpEntry, CHANGED_FIELDS), null,
            tmpEntry.charAt(2) == 'D'));
      } else if (tmpEntry.startsWith("2 ")) {
        // the original path is an entry of its own
        i++;
        tmpStatus.changes.add(new GitChange(Kind.RENAMED, getPath(tmpEntry, RENAMED_FIELDS), tmpEntries[i],
            tmpEntry.charAt(2) == 'R'));
      } else if (tmpEntry.startsWith("u ")) {
        tmpStatus.changes.add(new GitChange(Kind.CONFLICT, getPath(tmpEntry, UNMERGED_FIELDS), null, false));
      } else if (tmpEntry.startsWith("? ")) {
        tmpStatus.changes.add(new GitChange(Kind.UNTRACKED, tmpEntry.substring(2), null, false));
      }
    }
    return tmpStatus;
  }

  private static Kind getKind(final String aState) {
    if (aState.indexOf('D') >= 0) {
      return Kind.DELETED;
    }
    return aState.charAt(0) == 'A' || aState.charAt(1) == 'A' ? Kind.ADDED : Kind.MODIFIED;
  }

  private static String getPath(final String anEntry, final int aNoOfFields) {
    return anEntry.split(" ", aNoOfFields + 1)[aNoOfFields];
  }

  /**
   * @return the name of the branch or null if no branch is checked out
   */
  public String getBranch() {
    return branch;
  }

  /**
   * @return the name of the upstream branch or null if there is none
   */
  public String getUpstream() {
    return upstream;
  }

  /**
   * @return true if there is no commit so far
   */
  public boolean isInitial() {
    return initial;
  }

  /**
   * @return the number of commits not pushed so far
   */
  public int getAhead() {
    return ahead;
  }

  /**
   * @return the number of commits fetched but not merged so far
   */
  public int getBehind() {
    return behind;
  }

  /**
   * @return the changes
   */
  public List<GitChange> getChanges() {
    return Collections.unmodifiableList(changes);
  }
}
