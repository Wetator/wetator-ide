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


package org.wetator.ide.ui;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.wetator.Version;
import org.wetator.ide.WetatorIde;

/**
 * The versions of the ide and the most important parts.
 *
 * @author rbri
 */
public final class IdeVersion {

  private static final Logger LOG = LogManager.getLogger(IdeVersion.class);
  private static final String DEVELOPMENT = "development build";

  /**
   * @return the version of the ide
   */
  public static String getVersion() {
    final Properties tmpProperties = new Properties();
    try (InputStream tmpInput = WetatorIde.class.getResourceAsStream("version.properties")) {
      if (tmpInput != null) {
        tmpProperties.load(tmpInput);
      }
    } catch (final IOException e) {
      LOG.warn("Can't read the version.", e);
    }
    final String tmpVersion = tmpProperties.getProperty("version", "");
    // only maven replaces the placeholder
    return tmpVersion.isEmpty() || tmpVersion.startsWith("$") ? DEVELOPMENT : tmpVersion;
  }

  /**
   * @param aChromiumVersion the version of the embedded browser or null if it is not running
   * @return the names and the versions of the parts
   */
  public static Map<String, String> getParts(final String aChromiumVersion) {
    final Map<String, String> tmpResult = new LinkedHashMap<>();
    tmpResult.put("Wetator", Version.getVersion());
    tmpResult.put("HtmlUnit", Version.HTMLUNIT_VERSION);
    tmpResult.put("Chromium", aChromiumVersion == null ? "not available" : aChromiumVersion);
    tmpResult.put("Java", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
    tmpResult.put("System", System.getProperty("os.name") + " " + System.getProperty("os.version") + " ("
        + System.getProperty("os.arch") + ")");
    return tmpResult;
  }

  /**
   * @param aChromiumVersion the version of the embedded browser or null if it is not running
   * @return all the information as text; e.g. for a support request
   */
  public static String getDetails(final String aChromiumVersion) {
    final StringBuilder tmpResult = new StringBuilder("Wetator IDE: ").append(getVersion());
    for (final Map.Entry<String, String> tmpEntry : getParts(aChromiumVersion).entrySet()) {
      tmpResult.append('\n').append(tmpEntry.getKey()).append(": ").append(tmpEntry.getValue());
    }
    return tmpResult.toString();
  }

  /**
   * This class should not be instantiated.
   */
  private IdeVersion() {
    // nothing
  }
}
