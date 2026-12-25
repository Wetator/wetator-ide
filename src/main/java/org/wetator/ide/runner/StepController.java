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

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Decides whether the runner has to wait before executing the next command.<br>
 * This works from the outside based on the progress listener. If the engine supports a step mode by itself this is the
 * place to connect it.
 *
 * @author rbri
 */
public final class StepController {

  private boolean stepMode;
  private boolean stopped;
  private int permits;
  private Set<Breakpoint> breakpoints = Collections.emptySet();

  /**
   * The constructor.
   *
   * @param aStepModeFlag true to wait before the first command
   */
  public StepController(final boolean aStepModeFlag) {
    stepMode = aStepModeFlag;
  }

  /**
   * @param aCommand the command from the ide
   */
  public synchronized void handle(final RunnerCommand aCommand) {
    switch (aCommand) {
      case STEP:
        stepMode = true;
        permits = 1;
        break;
      case RESUME:
        stepMode = false;
        permits = 0;
        break;
      case PAUSE:
        stepMode = true;
        permits = 0;
        break;
      case STOP:
        stopped = true;
        break;
      default:
        throw new IllegalArgumentException("Unsupported command '" + aCommand + "'.");
    }
    notifyAll();
  }

  /**
   * @param aBreakpoints replaces all the current ones
   */
  public synchronized void setBreakpoints(final Collection<Breakpoint> aBreakpoints) {
    breakpoints = new HashSet<>(aBreakpoints);
  }

  /**
   * Has to be called before every command. Switches to the step mode if there is a breakpoint.
   *
   * @param aPosition the position of the command
   */
  public synchronized void commandReached(final Breakpoint aPosition) {
    if (breakpoints.contains(aPosition)) {
      stepMode = true;
      permits = 0;
    }
  }

  /**
   * @return true if the runner has to wait
   */
  public synchronized boolean isWaitRequired() {
    return !stopped && stepMode && permits == 0;
  }

  /**
   * @return true if the commands are executed step by step
   */
  public synchronized boolean isStepMode() {
    return stepMode;
  }

  /**
   * Waits until the next command can be executed.
   *
   * @throws RunStoppedError if the run was stopped
   */
  public synchronized void await() {
    while (isWaitRequired()) {
      try {
        wait();
      } catch (final InterruptedException e) {
        Thread.currentThread().interrupt();
        stopped = true;
      }
    }
    if (stopped) {
      throw new RunStoppedError();
    }
    permits = 0;
  }

  /**
   * Used to leave the engine. The engine continues with the next browser or the next test case for all exceptions; only
   * an error finishes the whole run in a clean way.
   */
  public static final class RunStoppedError extends Error {
    private static final long serialVersionUID = 1L;

    /**
     * The constructor.
     */
    public RunStoppedError() {
      super("The run was stopped by the user.");
    }
  }
}
