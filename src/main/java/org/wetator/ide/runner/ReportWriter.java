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
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.wetator.core.WetatorConfiguration;
import org.wetator.progresslistener.XSLTransformer;

/**
 * Creates the html report with the template that is part of the ide. Used if the configuration does not define a
 * template.<br>
 * The template is a copy of the 'xsl' directory of Wetator; the jar of Wetator does not contain it.
 *
 * @author rbri
 */
public final class ReportWriter {

  private static final String DIRECTORY = "report/";
  private static final String TEMPLATE = "run_report.xsl";
  /** It is not possible to list the content of a directory inside of a jar. */
  private static final List<String> RESOURCES = Collections.unmodifiableList(Arrays.asList(
      "arrow-down.png", "arrow-up.png", "browser-chrome.png", "browser-edge.png", "browser-firefox.png",
      "collapse-circle-blue.png", "collapse-circle.png", "collapse-square.png", "expand-circle-blue.png",
      "expand-circle.png", "expand-square.png", "file-highlighted.png", "file.png", "info-blue.png", "info-green.png",
      "jquery-1.12.4.min.js", "jquery.color-3.0.0.min.js", "ok.png", "wetator.png", "wetator_report.js",
      "x-error.png", "x-failure.png"));

  /**
   * Transforms the xml result; the report is stored in the output directory of the engine.
   *
   * @param aConfiguration the configuration used for the run
   * @return the report or null if there is no result
   * @throws IOException in case of problems with the files
   */
  public static File write(final WetatorConfiguration aConfiguration) throws IOException {
    final File tmpReport = new File(aConfiguration.getOutputDir(), TEMPLATE + ".html");
    if (!aConfiguration.getWetResultFile().isFile()) {
      return null;
    }
    // the transformer only logs the problems; never return the report of a previous run
    Files.deleteIfExists(tmpReport.toPath());

    // the transformer needs real files
    final Path tmpDirectory = Files.createTempDirectory("wetator-ide");
    try {
      Files.createDirectory(tmpDirectory.resolve("resources"));
      final File tmpTemplate = copy(TEMPLATE, tmpDirectory);
      for (final String tmpResource : RESOURCES) {
        copy("resources/" + tmpResource, tmpDirectory);
      }
      new XSLTransformer(aConfiguration.getWetResultFile())
          .transform(Collections.singletonList(tmpTemplate.getAbsolutePath()), aConfiguration.getOutputDir());
    } finally {
      FileUtils.deleteQuietly(tmpDirectory.toFile());
    }
    return tmpReport.isFile() ? tmpReport : null;
  }

  private static File copy(final String aName, final Path aDirectory) throws IOException {
    final Path tmpTarget = aDirectory.resolve(aName);
    try (InputStream tmpInput = ReportWriter.class.getResourceAsStream(DIRECTORY + aName)) {
      if (tmpInput == null) {
        throw new FileNotFoundException("Missing resource '" + aName + "'.");
      }
      Files.copy(tmpInput, tmpTarget);
    }
    return tmpTarget.toFile();
  }

  /**
   * This class should not be instantiated.
   */
  private ReportWriter() {
    // nothing
  }
}
