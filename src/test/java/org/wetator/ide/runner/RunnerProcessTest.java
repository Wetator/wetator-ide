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
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.wetator.ide.browser.PageLocation;
import org.wetator.ide.language.ConfigurationLocator;
import org.wetator.ide.runner.RunModel.Entry;
import org.wetator.ide.runner.RunModel.Status;
import org.wetator.ide.runner.RunnerMessage.Type;

import com.sun.net.httpserver.HttpServer;

/**
 * Runs real tests in a separate process.
 *
 * @author rbri
 */
public class RunnerProcessTest {

  private static final long TIMEOUT_IN_SECONDS = 60;
  private static final String PAGE = "<html><head><title>Demo</title></head><body>"
      + "<form><label for='n'>Name</label><input id='n' type='text'></form>"
      + "<button onclick=\"document.getElementById('o').innerText = 'Hello ' + document.getElementById('n').value\">"
      + "Greet</button><p id='o'></p></body></html>";

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private HttpServer server;
  private File config;
  private final RunModel model = new RunModel();
  private final Listener listener = new Listener();

  @Before
  public void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/", anExchange -> {
      final byte[] tmpContent = PAGE.getBytes(StandardCharsets.UTF_8);
      anExchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
      anExchange.sendResponseHeaders(200, tmpContent.length);
      anExchange.getResponseBody().write(tmpContent);
      anExchange.close();
    });
    server.start();
    // the blank tests the quoting also
    config = ConfigurationLocator.create(folder.newFolder("my tests"),
        "http://" + InetAddress.getLoopbackAddress().getHostAddress() + ":" + server.getAddress().getPort());
  }

  @After
  public void tearDown() {
    server.stop(0);
  }

  private File createTest(final String aName, final String... aLines) throws IOException {
    final File tmpFile = new File(config.getParentFile(), aName);
    Files.write(tmpFile.toPath(), Arrays.asList(aLines), StandardCharsets.UTF_8);
    return tmpFile;
  }

  private RunnerProcess start(final boolean aStepModeFlag, final File... aFiles) throws IOException {
    return new RunnerProcess(config, Arrays.asList(aFiles), aStepModeFlag, Collections.emptyList(), listener);
  }

  /**
   * Process all messages up to the given one.
   */
  private Entry waitFor(final Type aType) throws InterruptedException {
    while (true) {
      final RunnerMessage tmpMessage = listener.messages.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS);
      Assert.assertNotNull("No message " + aType + "; output: " + listener.output, tmpMessage);
      final Entry tmpEntry = model.handle(tmpMessage);
      if (tmpMessage.getType() == aType) {
        return tmpEntry;
      }
    }
  }

  private List<String> getResults() {
    final List<String> tmpResult = new ArrayList<>();
    for (final Entry tmpEntry : model.getEntries()) {
      tmpResult.add(tmpEntry.getDepth() + " " + tmpEntry.getLine() + " " + tmpEntry.getStatus());
    }
    return tmpResult;
  }

  @Test
  public void run() throws Exception {
    final File tmpTest = createTest("größe.wett", "# comment", "open-url || /", "set || Name || Bob",
        "click-on || Greet", "assert-content || Hello Bob", "assert-title || Wrong", "click-on || Missing",
        "assert-title || Demo");
    start(false, tmpTest);
    waitFor(Type.RUN_END);

    Assert.assertEquals(listener.output.toString(), Arrays.asList("0 0 ERROR", "1 0 ERROR", "2 1 NONE", "2 2 OK",
        "2 3 OK", "2 4 OK", "2 5 OK", "2 6 FAILED", "2 7 ERROR", "2 8 IGNORED"), getResults());
    Assert.assertEquals(tmpTest, model.getEntries().get(3).getFile());
    Assert.assertFalse(model.isSuccessful());

    final PageLocation tmpPage = model.getEntries().get(5).getPage();
    Assert.assertTrue(tmpPage.toUrl(), tmpPage.getFile().isFile());
    final String tmpContent = new String(Files.readAllBytes(tmpPage.getFile().toPath()), StandardCharsets.UTF_8);
    Assert.assertTrue(tmpContent, tmpContent.contains("Hello Bob"));
    Assert.assertTrue(tmpPage.toUrl(), tmpPage.toUrl().contains("?highlight="));
    Assert.assertEquals(0, listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS).intValue());
  }

  @Test
  public void runSuiteWithModule() throws Exception {
    createTest("module.wett", "open-url || /", "assert-title || ${1}");
    start(false, createTest("a.wett", "use-module || module.wett || Demo", "assert-content || Name"),
        createTest("b.wett", "open-url || /"));
    waitFor(Type.RUN_END);
    Assert.assertEquals(listener.output.toString(),
        Arrays.asList("0 0 OK", "1 0 OK", "2 1 OK", "3 1 OK", "3 2 OK", "2 2 OK", "0 0 OK", "1 0 OK", "2 1 OK"),
        getResults());
    Assert.assertTrue(model.isSuccessful());
  }

  @Test
  public void pageBefore() throws Exception {
    final File tmpTest = createTest("a.wett", "open-url || /", "click-on || Greet", "assert-content || Wrong");
    start(false, tmpTest);
    waitFor(Type.RUN_END);

    Assert.assertNull(model.getWorstEntry(tmpTest, 1).getPageBefore());
    final Entry tmpClick = model.getWorstEntry(tmpTest, 2);
    Assert.assertEquals(listener.output.toString(), Status.OK, tmpClick.getStatus());
    // the same page but with the button highlighted
    Assert.assertEquals(model.getWorstEntry(tmpTest, 1).getPage().getFile(), tmpClick.getPageBefore().getFile());
    Assert.assertTrue(tmpClick.getPageBefore().toUrl().contains("?highlight="));
    Assert.assertNotEquals(tmpClick.getPageBefore().getFile(), tmpClick.getPage().getFile());
    Assert.assertFalse(model.getWorstEntry(tmpTest, 1).hasUsedControl());
    Assert.assertTrue(tmpClick.hasUsedControl());
    // the engine saves the page again
    final Entry tmpAssert = model.getWorstEntry(tmpTest, 3);
    Assert.assertEquals(Status.FAILED, tmpAssert.getStatus());
    Assert.assertNotNull(tmpAssert.getPage());
    Assert.assertFalse(tmpAssert.hasUsedControl());
    Assert.assertNull(model.getWorstEntry(tmpTest, 4));
  }

  @Test
  public void report() throws Exception {
    start(false, createTest("a.wett", "open-url || /"));
    waitFor(Type.RUN_END);

    final File tmpReport = model.getReportFile();
    Assert.assertNotNull(listener.output.toString(), tmpReport);
    Assert.assertEquals(new File(config.getParentFile(), "logs/run_report.xsl.html").getCanonicalFile(),
        tmpReport.getCanonicalFile());
    final String tmpContent = new String(Files.readAllBytes(tmpReport.toPath()), StandardCharsets.UTF_8);
    Assert.assertTrue(tmpContent, tmpContent.contains("a.wett"));

    // all the images and scripts have to be there
    final Matcher tmpMatcher = Pattern.compile("resources/[\\w.-]+").matcher(tmpContent);
    int tmpCount = 0;
    while (tmpMatcher.find()) {
      Assert.assertTrue(tmpMatcher.group(), new File(tmpReport.getParentFile(), tmpMatcher.group()).isFile());
      tmpCount++;
    }
    Assert.assertTrue(tmpCount > 0);

    Assert.assertEquals(0, listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS).intValue());
    final String tmpOutput = String.join("\n", listener.output);
    Assert.assertTrue(tmpOutput, tmpOutput.contains("Success\n"));
    Assert.assertTrue(tmpOutput, tmpOutput.contains(tmpReport.getPath()));
  }

  @Test
  public void step() throws Exception {
    final RunnerProcess tmpRunner = start(true,
        createTest("a.wett", "# comment", "open-url || /", "assert-title || Demo", "click-on || Greet",
            "assert-content || Hello"));

    Assert.assertEquals(2, waitFor(Type.PAUSED).getLine());
    Assert.assertEquals(Status.WAITING, model.getEntries().get(3).getStatus());
    tmpRunner.send(RunnerCommand.STEP);

    final Entry tmpTitle = waitFor(Type.PAUSED);
    Assert.assertEquals(3, tmpTitle.getLine());
    Assert.assertEquals(Status.OK, model.getEntries().get(3).getStatus());
    // nothing is executed while waiting
    Assert.assertNull(listener.messages.poll(1, TimeUnit.SECONDS));
    tmpRunner.send(RunnerCommand.STEP);

    // in step mode there is always a fresh page
    Assert.assertEquals(4, waitFor(Type.PAUSED).getLine());
    Assert.assertNotEquals(model.getEntries().get(3).getPage(), tmpTitle.getPage());

    tmpRunner.send(RunnerCommand.RESUME);
    waitFor(Type.RUN_END);
    Assert.assertTrue(model.isSuccessful());
    Assert.assertEquals(0, listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS).intValue());
  }

  @Test
  public void breakpoints() throws Exception {
    final File tmpModule = createTest("größe.wett", "open-url || /", "assert-title || Demo");
    // the engine reports the name of the module as sub/../größe.wett
    Files.createDirectory(new File(config.getParentFile(), "sub").toPath());
    final File tmpTest = createTest("a.wett", "use-module || sub/../größe.wett", "assert-title || Demo",
        "assert-title || Demo", "assert-title || Demo", "assert-title || Demo");
    final RunnerProcess tmpRunner = new RunnerProcess(config, Arrays.asList(tmpTest), false,
        Arrays.asList(new Breakpoint(tmpModule, 2), new Breakpoint(tmpTest, 3), new Breakpoint(tmpModule, 9)),
        listener);

    final Entry tmpFirst = waitFor(Type.PAUSED);
    Assert.assertEquals(2, tmpFirst.getLine());
    // the first command of the module is done
    Assert.assertEquals(Status.OK, model.getWorstEntry(tmpFirst.getFile(), 1).getStatus());
    tmpRunner.send(RunnerCommand.RESUME);

    Assert.assertEquals(3, waitFor(Type.PAUSED).getLine());
    // step mode from now on
    tmpRunner.send(RunnerCommand.STEP);
    Assert.assertEquals(4, waitFor(Type.PAUSED).getLine());

    tmpRunner.setBreakpoints(Arrays.asList(new Breakpoint(tmpTest, 5)));
    tmpRunner.send(RunnerCommand.RESUME);
    Assert.assertEquals(5, waitFor(Type.PAUSED).getLine());

    tmpRunner.setBreakpoints(Collections.emptyList());
    tmpRunner.send(RunnerCommand.RESUME);
    waitFor(Type.RUN_END);
    Assert.assertTrue(listener.output.toString(), model.isSuccessful());
  }

  @Test
  public void stopWhileWaiting() throws Exception {
    final File tmpTest = createTest("a.wett", "open-url || /", "assert-title || Demo");
    final RunnerProcess tmpRunner = start(true, tmpTest, createTest("b.wett", "open-url || /"));
    waitFor(Type.PAUSED);
    tmpRunner.stop();
    waitFor(Type.RUN_END);
    model.terminated();

    // nothing of the second test
    for (final Entry tmpEntry : model.getEntries()) {
      Assert.assertTrue(tmpEntry.isGroup() || tmpTest.equals(tmpEntry.getFile()));
      Assert.assertNotEquals(Status.ERROR, tmpEntry.getStatus());
    }
    Assert.assertEquals(0, listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS).intValue());
    final String tmpOutput = String.join("\n", listener.output);
    Assert.assertFalse(tmpOutput, tmpOutput.contains("RunStoppedError"));
    Assert.assertTrue(new File(config.getParentFile(), "logs/wetresult.xml").isFile());
  }

  @Test
  public void stopBlockedCommand() throws Exception {
    final RunnerProcess tmpRunner = start(false, createTest("a.wett", "open-url || /", "wait || 120"));
    waitFor(Type.COMMAND_START);
    waitFor(Type.COMMAND_START);
    tmpRunner.stop();
    Assert.assertNotNull("Still running", listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS));
    Assert.assertFalse(tmpRunner.isAlive());
  }

  @Test
  public void invalidConfiguration() throws Exception {
    Files.write(config.toPath(), "wetator.browser = Firefox".getBytes(StandardCharsets.ISO_8859_1));
    start(false, createTest("a.wett", "open-url || /"));
    final Entry tmpError = waitFor(Type.ERROR);
    Assert.assertTrue(tmpError.getMessage(), tmpError.getMessage().contains("wetator.baseUrl"));
    waitFor(Type.RUN_END);
    Assert.assertEquals(1, listener.exitCodes.poll(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS).intValue());
  }

  /**
   * Collects everything.
   */
  private static final class Listener implements IRunnerListener {
    private final BlockingQueue<RunnerMessage> messages = new LinkedBlockingQueue<>();
    private final BlockingQueue<Integer> exitCodes = new LinkedBlockingQueue<>();
    private final BlockingQueue<String> output = new LinkedBlockingQueue<>();

    @Override
    public void messageReceived(final RunnerMessage aMessage) {
      messages.add(aMessage);
    }

    @Override
    public void outputReceived(final String aLine) {
      output.add(aLine);
    }

    @Override
    public void terminated(final int anExitCode) {
      exitCodes.add(anExitCode);
    }
  }
}
