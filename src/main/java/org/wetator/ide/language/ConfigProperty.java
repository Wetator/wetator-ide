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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.wetator.backend.IBrowser.BrowserType;
import org.wetator.commandset.IncubatorCommandSet;
import org.wetator.commandset.SqlCommandSet;
import org.wetator.core.WetatorConfiguration;

/**
 * The description of a property supported by the engine.<br>
 * The engine does not provide this information; if there are new properties they have to be added here.
 *
 * @author rbri
 */
public final class ConfigProperty {

  /**
   * The type of the value.
   */
  public enum Type {
    /** Any text. */
    TEXT,
    /** An integer. */
    NUMBER,
    /** True or false. */
    BOOLEAN,
    /** A list of browsers. */
    BROWSERS,
    /** An existing file. */
    FILE,
    /** A list of existing files. */
    FILES,
    /** A directory; created if needed. */
    DIRECTORY,
    /** The name of a class. */
    CLASS,
    /** A list of class names. */
    CLASSES,
    /** Every value except the empty one is the same as true. */
    FLAG
  }

  /** The prefix for the definition of a mime type. */
  public static final String MIME_TYPE_PREFIX = WetatorConfiguration.PROPERTY_UPLOAD_MIME_TYPE + ".";
  /** The prefix for the definition of a database connection. */
  public static final String DB_PREFIX = WetatorConfiguration.PROPERTY_PREFIX + "db.";
  /** The names of the database connections. */
  public static final String DB_CONNECTIONS = DB_PREFIX + "connections";
  /** The parts needed for every database connection. */
  public static final List<String> DB_PARTS = Collections
      .unmodifiableList(Arrays.asList("driver", "url", "user", "password"));

  private static final List<ConfigProperty> PROPERTIES = createProperties();

  private final String name;
  private final Type type;
  private final String defaultValue;
  private final String description;
  private int minimum = Integer.MIN_VALUE;
  private List<String> suggestions = Collections.emptyList();

  private ConfigProperty(final String aName, final Type aType, final String aDefaultValue,
      final String aDescription) {
    name = aName;
    type = aType;
    defaultValue = aDefaultValue;
    description = aDescription;
  }

  private static List<ConfigProperty> createProperties() {
    final List<ConfigProperty> tmpResult = new ArrayList<>();
    add(tmpResult, WetatorConfiguration.PROPERTY_BASE_URL, Type.TEXT, null,
        "Required. The url of the application to test; used for all relative urls in open-url.");

    final List<String> tmpBrowsers = new ArrayList<>();
    for (final BrowserType tmpBrowserType : BrowserType.values()) {
      tmpBrowsers.add(tmpBrowserType.getSymbol());
    }
    add(tmpResult, WetatorConfiguration.PROPERTY_BROWSER_TYPE, Type.BROWSERS, BrowserType.FIREFOX_ESR.getSymbol(),
        "The comma separated list of browsers used for every test.").suggestions = tmpBrowsers;
    add(tmpResult, WetatorConfiguration.PROPERTY_ACCEPT_LANGUAGE, Type.TEXT, "en-us,en;q=0.8,de-de;q=0.5,de;q=0.3",
        "The Accept-Language header of the browser.");
    // the engine calculates the delay based on (speed / 60)
    add(tmpResult, WetatorConfiguration.PROPERTY_TYPING_SPEED, Type.NUMBER, "200",
        "The typing speed of the simulated user in keystrokes per minute.").minimum = 60;
    add(tmpResult, WetatorConfiguration.PROPERTY_JAVASCRIPT_TIMEOUT, Type.NUMBER, "1",
        "The time in seconds to wait for javascript jobs after an action.").minimum = 1;
    add(tmpResult, WetatorConfiguration.PROPERTY_HTTP_TIMEOUT, Type.NUMBER, "90",
        "The time in seconds to wait for a http response.").minimum = 1;

    add(tmpResult, WetatorConfiguration.PROPERTY_OUTPUT_DIR, Type.DIRECTORY, "./logs",
        "The directory for the results; relative to the configuration file.");
    add(tmpResult, WetatorConfiguration.PROPERTY_DISTINCT_OUTPUT, Type.BOOLEAN, "false",
        "If true every run uses a new subdirectory of the output directory.");
    add(tmpResult, WetatorConfiguration.PROPERTY_XSL_TEMPLATES, Type.FILES, null,
        "The comma separated list of xsl templates used to create the reports.");
    add(tmpResult, WetatorConfiguration.PROPERTY_RETROSPECT, Type.NUMBER, "-1",
        "The number of steps to log in detail if there is an error; -1 disables this.");
    add(tmpResult, WetatorConfiguration.PROPERTY_JS_DEBUGGER, Type.FLAG, null,
        "Any value starts the javascript debugger; remove the property to disable it.")
            .suggestions = Arrays.asList("on");
    add(tmpResult, WetatorConfiguration.PROPERTY_PREFIX + "jsJobFilterFile", Type.FILE, null,
        "The file with the patterns of the javascript jobs to ignore.");
    add(tmpResult, WetatorConfiguration.PROPERTY_SCRIPT_PRE_PROCESSOR, Type.CLASS, null,
        "The class used to patch javascript before it is executed.")
            .suggestions = Arrays.asList("org.htmlunit.javascript.preprocessor.HtmxTwoZeroSevenScriptPreProcessor");

    add(tmpResult, WetatorConfiguration.PROPERTY_COMMAND_SETS, Type.CLASSES, null,
        "The comma separated list of additional command sets.").suggestions = Arrays
            .asList(IncubatorCommandSet.class.getName(), SqlCommandSet.class.getName());
    add(tmpResult, WetatorConfiguration.PROPERTY_CONTROLS, Type.CLASSES, null,
        "The comma separated list of additional controls.");
    add(tmpResult, WetatorConfiguration.PROPERTY_SCRIPTERS, Type.CLASSES, null,
        "The comma separated list of additional scripters.");
    add(tmpResult, WetatorConfiguration.PROPERTY_WPATH_SEPARATOR, Type.TEXT,
        WetatorConfiguration.DEFAULT_WPATH_SEPARATOR, "The separator for the parts of a wpath.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PREFIX + "scripter.excel.locale", Type.TEXT, null,
        "The locale used to read tests written in excel; the default is the locale of the system.")
            .suggestions = Arrays.asList("de", "en");

    add(tmpResult, WetatorConfiguration.PROPERTY_PROXY_HOST, Type.TEXT, null,
        "The name of the proxy; the port is required also.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PROXY_PORT, Type.NUMBER, null, "The port of the proxy.").minimum = 0;
    add(tmpResult, WetatorConfiguration.PROPERTY_PROXY_HOSTS_TO_BYPASS, Type.TEXT, null,
        "The hosts accessed without the proxy; separated by |, * is supported as wildcard.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PROXY_USER, Type.TEXT, null, "The user for the proxy.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PREFIX + "proxyPassword", Type.TEXT, null,
        "The password for the proxy.");

    add(tmpResult, WetatorConfiguration.PROPERTY_BASIC_AUTH_USER, Type.TEXT, null,
        "The user for basic authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PREFIX + "basicAuthPassword", Type.TEXT, null,
        "The password for basic authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_NTLM_USER, Type.TEXT, null, "The user for NTLM authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_PREFIX + "ntlmPassword", Type.TEXT, null,
        "The password for NTLM authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_NTLM_WORKSTATION, Type.TEXT, null,
        "The workstation for NTLM authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_NTLM_DOMAIN, Type.TEXT, null, "The domain for NTLM authentication.");
    add(tmpResult, WetatorConfiguration.PROPERTY_CLIENT_CERTIFICATE_KEY_STORE_URL, Type.TEXT, null,
        "The url of the key store with the client certificates.");
    add(tmpResult, WetatorConfiguration.PROPERTY_CLIENT_CERTIFICATE_KEY_STORE_TYPE, Type.TEXT, null,
        "The type of the key store.").suggestions = Arrays.asList("jks", "pkcs12");
    add(tmpResult, WetatorConfiguration.PROPERTY_CLIENT_CERTIFICATE_KEY_STORE_PASSWORD, Type.TEXT, null,
        "The password of the key store.");

    add(tmpResult, DB_CONNECTIONS, Type.TEXT, null,
        "The comma separated names of the database connections for the sql commands. "
            + "For every name driver, url, user and password have to be defined.");
    return Collections.unmodifiableList(tmpResult);
  }

  private static ConfigProperty add(final List<ConfigProperty> aResult, final String aName, final Type aType,
      final String aDefaultValue, final String aDescription) {
    final ConfigProperty tmpProperty = new ConfigProperty(aName, aType, aDefaultValue, aDescription);
    aResult.add(tmpProperty);
    return tmpProperty;
  }

  /**
   * @return all the properties with a fixed name
   */
  public static List<ConfigProperty> getProperties() {
    return PROPERTIES;
  }

  /**
   * @param aName the name of the property
   * @return the description or null if the property is unknown
   */
  public static ConfigProperty find(final String aName) {
    for (final ConfigProperty tmpProperty : PROPERTIES) {
      if (tmpProperty.name.equals(aName)) {
        return tmpProperty;
      }
    }
    if (aName.startsWith(MIME_TYPE_PREFIX) && aName.length() > MIME_TYPE_PREFIX.length()) {
      return createMimeType(aName);
    }
    if (aName.startsWith(DB_PREFIX)) {
      final String tmpPart = aName.substring(aName.lastIndexOf('.') + 1);
      if (DB_PARTS.contains(tmpPart) && aName.length() > DB_PREFIX.length() + tmpPart.length() + 1) {
        return createDbPart(aName, tmpPart);
      }
    }
    return null;
  }

  private static ConfigProperty createMimeType(final String aName) {
    return new ConfigProperty(aName, Type.TEXT, null,
        "The mime type for uploaded files with the extension '" + aName.substring(MIME_TYPE_PREFIX.length()) + "'.");
  }

  private static ConfigProperty createDbPart(final String aName, final String aPart) {
    return new ConfigProperty(aName, "driver".equals(aPart) ? Type.CLASS : Type.TEXT, null,
        "The " + aPart + " of the database connection.");
  }

  /**
   * @return the name
   */
  public String getName() {
    return name;
  }

  /**
   * @return the type
   */
  public Type getType() {
    return type;
  }

  /**
   * @return the default value or null
   */
  public String getDefaultValue() {
    return defaultValue;
  }

  /**
   * @return the description
   */
  public String getDescription() {
    return description;
  }

  /**
   * @return the smallest number supported by the engine
   */
  public int getMinimum() {
    return minimum;
  }

  /**
   * @return well known values
   */
  public List<String> getSuggestions() {
    return suggestions;
  }

  /**
   * @return true if there is more than one value possible
   */
  public boolean isList() {
    return type == Type.BROWSERS || type == Type.CLASSES || type == Type.FILES;
  }
}
