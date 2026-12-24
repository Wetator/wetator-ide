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

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.wetator.commandset.DefaultCommandSet;
import org.wetator.commandset.IncubatorCommandSet;
import org.wetator.core.CommandDescriptor;
import org.wetator.core.ICommandSet;
import org.wetator.core.ParameterDescriptor;
import org.wetator.core.ParameterDescriptor.ParameterType;
import org.wetator.core.WetatorConfiguration;

/**
 * All the commands and variables available for the scripts using a given configuration.<br>
 * The information is provided by the command sets of the engine.
 *
 * @author rbri
 */
public final class CommandCatalog {

  private static final Logger LOG = LogManager.getLogger(CommandCatalog.class);

  private final Map<String, CommandDescriptor> commands = new TreeMap<>();
  private final Collection<String> variables = new TreeSet<>();
  private final List<String> problems = new ArrayList<>();

  /**
   * @return a catalog with the default and the incubator commands
   */
  public static CommandCatalog createDefault() {
    final CommandCatalog tmpCatalog = new CommandCatalog();
    tmpCatalog.add(new DefaultCommandSet());
    tmpCatalog.add(new IncubatorCommandSet());
    return tmpCatalog;
  }

  /**
   * @param aConfigFile the wetator configuration; if null the default catalog is returned
   * @return a catalog with the default commands and all the command sets from the configuration
   */
  public static CommandCatalog load(final File aConfigFile) {
    if (aConfigFile == null || !aConfigFile.isFile()) {
      return createDefault();
    }

    final CommandCatalog tmpCatalog = new CommandCatalog();
    tmpCatalog.add(new DefaultCommandSet());

    final Properties tmpProperties = tmpCatalog.read(aConfigFile);
    final String tmpCommandSets = tmpProperties.getProperty(WetatorConfiguration.PROPERTY_COMMAND_SETS, "");
    for (final String tmpClassName : tmpCommandSets.split(",")) {
      if (!tmpClassName.isBlank()) {
        tmpCatalog.addCommandSet(tmpClassName.trim());
      }
    }
    tmpCatalog.addVariables(tmpProperties);
    final File tmpVariablesFile = ConfigurationLocator.getVariablesFile(aConfigFile);
    if (tmpVariablesFile.isFile()) {
      tmpCatalog.addVariables(tmpCatalog.read(tmpVariablesFile));
    }
    return tmpCatalog;
  }

  private Properties read(final File aFile) {
    final Properties tmpProperties = new Properties();
    // same encoding as used by the engine
    try (Reader tmpReader = Files.newBufferedReader(aFile.toPath(), StandardCharsets.ISO_8859_1)) {
      tmpProperties.load(tmpReader);
    } catch (final IOException | IllegalArgumentException e) {
      LOG.warn("Can't read configuration '" + aFile + "'.", e);
      problems.add("Can't read configuration '" + aFile + "' (" + e.getMessage() + ").");
    }
    return tmpProperties;
  }

  private void addVariables(final Properties aProperties) {
    for (final String tmpName : aProperties.stringPropertyNames()) {
      if (tmpName.startsWith(WetatorConfiguration.VARIABLE_PREFIX)) {
        // secret variables have a second prefix
        variables.add(tmpName.replaceFirst("^\\$\\$?", ""));
      }
    }
  }

  private void addCommandSet(final String aClassName) {
    try {
      add((ICommandSet) Class.forName(aClassName).getDeclaredConstructor().newInstance());
    } catch (final ReflectiveOperationException | ClassCastException | LinkageError e) {
      LOG.warn("Can't load command set '" + aClassName + "'.", e);
      problems.add("Can't load command set '" + aClassName + "'.");
    }
  }

  private void add(final ICommandSet aCommandSet) {
    for (final String tmpName : aCommandSet.getCommandNames()) {
      CommandDescriptor tmpDescriptor = aCommandSet.getCommandDescriptor(tmpName);
      if (tmpDescriptor == null) {
        tmpDescriptor = new CommandDescriptor(tmpName, aCommandSet.getClass().getName(), Collections.emptyList(), false,
            null);
      }
      commands.put(tmpName, tmpDescriptor);
    }
  }

  /**
   * @return all commands sorted by name
   */
  public Collection<CommandDescriptor> getCommands() {
    return Collections.unmodifiableCollection(commands.values());
  }

  /**
   * @param aName the normalized name
   * @return the descriptor or null if the command is unknown
   */
  public CommandDescriptor getCommand(final String aName) {
    return commands.get(aName);
  }

  /**
   * @return the names of the variables defined by the configuration (without the $)
   */
  public Collection<String> getVariables() {
    return Collections.unmodifiableCollection(variables);
  }

  /**
   * @return the problems detected during load
   */
  public List<String> getProblems() {
    return Collections.unmodifiableList(problems);
  }

  /**
   * @param aCommandName the normalized name of the command
   * @param anIndex the index of the parameter (starting with 0)
   * @return the descriptor or null if not available
   */
  public ParameterDescriptor getParameter(final String aCommandName, final int anIndex) {
    final CommandDescriptor tmpCommand = getCommand(aCommandName);
    if (tmpCommand == null || anIndex < 0 || anIndex >= tmpCommand.getParameterCount()) {
      return null;
    }
    return tmpCommand.getParameters().get(anIndex);
  }

  /**
   * The descriptors declare more parameters as required than the commands really do. 'set' uses the focused control if
   * there is no wpath and 'assert-set' compares with the empty string if there is no value.
   *
   * @param aCommandName the normalized name of the command
   * @param aParameter the parameter
   * @return true if the command fails without a value for this parameter
   */
  public boolean isRequired(final String aCommandName, final ParameterDescriptor aParameter) {
    if ("set".equals(aCommandName) || "assert-set".equals(aCommandName) && aParameter.getPosition() > 0) {
      return false;
    }
    return aParameter.isRequired();
  }

  /**
   * @param aCommand the descriptor
   * @return a readable signature like 'assert-content || pattern [|| timeout]'
   */
  public String getSignature(final CommandDescriptor aCommand) {
    final StringBuilder tmpResult = new StringBuilder(aCommand.getName());
    for (final ParameterDescriptor tmpParameter : aCommand.getParameters()) {
      final boolean tmpRequired = isRequired(aCommand.getName(), tmpParameter);
      tmpResult.append(tmpRequired ? " || " : " [|| ").append(tmpParameter.getName());
      if (tmpParameter.getType() == ParameterType.LONG) {
        tmpResult.append(" (number)");
      }
      if (!tmpRequired) {
        tmpResult.append(']');
      }
    }
    return tmpResult.toString();
  }
}
