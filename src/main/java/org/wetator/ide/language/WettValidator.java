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
import java.util.ArrayList;
import java.util.List;

import org.wetator.core.CommandDescriptor;
import org.wetator.core.ParameterDescriptor;
import org.wetator.core.ParameterDescriptor.ParameterType;

/**
 * Checks a wett script without running it.
 *
 * @author rbri
 */
public final class WettValidator {

  private static final int MAX_PARAMETERS = 3;
  private static final String VARIABLE_START = "${";

  private final CommandCatalog catalog;

  /**
   * The constructor.
   *
   * @param aCatalog the available commands
   */
  public WettValidator(final CommandCatalog aCatalog) {
    catalog = aCatalog;
  }

  /**
   * @param aText the content of the script
   * @param aDirectory the directory of the script, used to look up modules; may be null
   * @return the list of problems
   */
  public List<WettProblem> validate(final String aText, final File aDirectory) {
    final List<WettProblem> tmpResult = new ArrayList<>();
    for (final WettCommand tmpCommand : WettParser.parse(aText)) {
      if (!tmpCommand.isDisabled()) {
        validate(tmpCommand, aDirectory, tmpResult);
      }
    }
    return tmpResult;
  }

  private void validate(final WettCommand aCommand, final File aDirectory, final List<WettProblem> aResult) {
    final CommandDescriptor tmpDescriptor = catalog.getCommand(aCommand.getName());
    if (tmpDescriptor == null) {
      add(aResult, "Unknown command '" + aCommand.getName() + "'.", true, aCommand, aCommand.getNamePart());
      return;
    }

    final List<WettParameter> tmpParameters = aCommand.getParameters();
    for (final ParameterDescriptor tmpParameter : tmpDescriptor.getParameters()) {
      final int tmpIndex = tmpParameter.getPosition();
      if (tmpIndex >= tmpParameters.size() || tmpParameters.get(tmpIndex).getText().isEmpty()) {
        if (catalog.isRequired(aCommand.getName(), tmpParameter)) {
          add(aResult, "The command '" + aCommand.getName() + "' requires the parameter '" + tmpParameter.getName()
              + "'.", true, aCommand, aCommand.getNamePart());
        }
      } else if (tmpParameter.getType() == ParameterType.LONG) {
        validateNumber(aCommand, tmpParameter, tmpParameters.get(tmpIndex), aResult);
      }
    }

    // commands without any metadata declare no parameters, therefore this is only a warning
    for (int i = tmpDescriptor.getParameterCount(); i < tmpParameters.size(); i++) {
      if (!tmpParameters.get(i).getText().isEmpty()) {
        final String tmpMessage = i >= MAX_PARAMETERS ? "Only " + MAX_PARAMETERS + " parameters are supported."
            : "The command '" + aCommand.getName() + "' does not use this parameter.";
        add(aResult, tmpMessage, false, aCommand, tmpParameters.get(i));
      }
    }

    if ("use-module".equals(aCommand.getName()) && aDirectory != null && !tmpParameters.isEmpty()) {
      validateModule(aCommand, aDirectory, tmpParameters.get(0), aResult);
    }
  }

  private static void validateNumber(final WettCommand aCommand, final ParameterDescriptor aDescriptor,
      final WettParameter aParameter, final List<WettProblem> aResult) {
    if (aParameter.getText().contains(VARIABLE_START)) {
      return;
    }
    try {
      Long.parseLong(aParameter.getText());
    } catch (final NumberFormatException e) {
      add(aResult, "The parameter '" + aDescriptor.getName() + "' has to be a number.", true, aCommand, aParameter);
    }
  }

  private static void validateModule(final WettCommand aCommand, final File aDirectory, final WettParameter aParameter,
      final List<WettProblem> aResult) {
    final String tmpName = aParameter.getText();
    if (tmpName.isEmpty() || tmpName.contains(VARIABLE_START)) {
      return;
    }
    File tmpModule = new File(tmpName);
    if (!tmpModule.isAbsolute()) {
      tmpModule = new File(aDirectory, tmpName);
    }
    if (!tmpModule.isFile()) {
      add(aResult, "The module '" + tmpName + "' does not exist.", true, aCommand, aParameter);
    }
  }

  private static void add(final List<WettProblem> aResult, final String aMessage, final boolean anErrorFlag,
      final WettCommand aCommand, final WettParameter aPart) {
    aResult.add(new WettProblem(aMessage, anErrorFlag, aCommand.getFirstLine(), aPart.getStartOffset(),
        aPart.getEndOffset()));
  }
}
