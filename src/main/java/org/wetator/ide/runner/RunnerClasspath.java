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
import java.util.ArrayList;
import java.util.List;

/**
 * The classpath for the runner process; this is the one the ide was started with.
 *
 * @author rbri
 */
public final class RunnerClasspath {

  /** One class from every library the engine can't work without. */
  private static final String[] REQUIRED_CLASSES = { "org.wetator.core.WetatorEngine", "org.htmlunit.WebClient",
      "org.htmlunit.corejs.javascript.Context", "org.apache.http.client.HttpClient",
      "org.apache.logging.log4j.core.LoggerContext", "org.apache.commons.io.FileUtils", "dk.brics.automaton.Automaton",
      "com.sun.xml.xsom.parser.XSOMParser", "org.apache.poi.ss.usermodel.Workbook",
      "org.apache.pdfbox.pdmodel.PDDocument" };

  /**
   * @return the classpath; all the entries are absolute because the runner uses a different working directory
   */
  static String get() {
    return toAbsolute(System.getProperty("java.class.path"));
  }

  /**
   * @param aClasspath the classpath
   * @return the classpath with absolute entries
   */
  static String toAbsolute(final String aClasspath) {
    final List<String> tmpResult = new ArrayList<>();
    for (final String tmpEntry : aClasspath.split(File.pathSeparator)) {
      if (!tmpEntry.isEmpty()) {
        tmpResult.add(new File(tmpEntry).getAbsolutePath());
      }
    }
    return String.join(File.pathSeparator, tmpResult);
  }

  /**
   * @return the names of the classes that are not available
   */
  static List<String> findMissingClasses() {
    final List<String> tmpResult = new ArrayList<>();
    for (final String tmpName : REQUIRED_CLASSES) {
      try {
        Class.forName(tmpName, false, RunnerClasspath.class.getClassLoader());
      } catch (final ClassNotFoundException | LinkageError e) {
        tmpResult.add(tmpName);
      }
    }
    return tmpResult;
  }

  /**
   * @return null if everything is fine; otherwise a text with all the information needed to fix the classpath
   */
  public static String describeProblem() {
    final List<String> tmpMissing = findMissingClasses();
    if (tmpMissing.isEmpty()) {
      return null;
    }
    final StringBuilder tmpResult = new StringBuilder(
        "The tests can't be executed because there are libraries missing in the classpath of the ide.\n");
    tmpResult.append("Check the build path of the project and the classpath of the launch configuration.\n");
    tmpResult.append("\nClasses not found:\n");
    for (final String tmpName : tmpMissing) {
      tmpResult.append("  ").append(tmpName).append('\n');
    }
    tmpResult.append("\nClasspath:\n");
    for (final String tmpEntry : get().split(File.pathSeparator)) {
      tmpResult.append("  ").append(tmpEntry).append(new File(tmpEntry).exists() ? "" : "   <-- does not exist")
          .append('\n');
    }
    return tmpResult.toString();
  }

  /**
   * This class should not be instantiated.
   */
  private RunnerClasspath() {
    // nothing
  }
}
