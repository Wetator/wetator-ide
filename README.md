# Wetator IDE

A small desktop application to edit and run [Wetator](https://www.wetator.org) tests in the wett format.

* editor with syntax highlighting, suggestions (commands, modules, variables, values already used in the file) and
  problem markers
* the same for the configuration (`wetator.config`) and the variables file (`wetator.variables`)
* run a file, or run it step by step; after every command the page is shown the way HtmlUnit sees it, the used control
  is highlighted
* run all the selected files and folders together
* git: view of the changes, diff, commit, push and pull

## Setup

Required: Java 17 or later, Maven 3.9, Eclipse, and git as part of the PATH.

1. The version of Wetator is defined by `wetator.version` in the `pom.xml`. If you change it, update the versions of the
   libraries needed by Wetator also (see the comments there).

2. Eclipse: run `mvn compile` once to download the libraries, then *File > Import > Existing Projects into Workspace*.
   The project does not use m2e; the variable `M2_REPO` has to point to your local Maven repository. Start it with
   *Run As > Java Application* on `WetatorIde` or with `Wetator IDE.launch`.

   Without Eclipse: `mvn compile exec:exec`

With the first start the Chromium binaries for the preview are downloaded to `<user home>/.wetator-ide/jcef`. Behind a
proxy add `-Dhttps.proxyHost=... -Dhttps.proxyPort=...` to the VM arguments of the launch configuration. If the download
is not possible everything else is still working and the pages can be opened with the browser of the system.

`mvn verify` runs the tests and Checkstyle, PMD and SpotBugs with the rules from Wetator.

## Usage

The ide works with projects. A project is a directory with a `wetator.config`; all the tests are in this directory or
below. The first start shows a page to open or create a project (try `samples/wetator_testform`), later on the ide
starts with the last one. To switch use *File > Open project...*; all files of the current project are closed.

| Key                 | Action                                        |
|---------------------|-----------------------------------------------|
| Ctrl+Space          | suggestions                                   |
| Ctrl+F11            | run the current file                          |
| F11                 | run the current file step by step             |
| Ctrl+Shift+F11      | run the files and folders selected on the left |
| Ctrl+Shift+B        | set or remove a breakpoint                    |
| F6 / F8 / F7        | next command / resume / pause                 |
| Ctrl+F2             | stop                                          |
| F1                  | online documentation                          |

* All files are saved before a run and before commit or pull.
* The `wetator.config` is searched in the directory of the test and then in the parent directories up to the
  project; therefore a sub directory might have its own one. Files from outside can be edited, but to run them there has
  to be a `wetator.config` in the same directory.
* *File > Open configuration* opens the configuration used for the current file.
* Configuration files are read and written with the encoding the engine uses (ISO-8859-1). All other chars are replaced
  by an unicode escape during save.
* The report is shown in the preview at the end of a run. Select a result, or click on the ruler of the editor beside of
  the command, to see the page after this command. The two icons on the left of the ruler (the same as in the report)
  show the page before or after the command; the first one is only available if the command has used a control.
  *Report* above the preview switches between the report and the last page.
  Use the context menu of the preview to change the zoom; there is one for the pages and another one for the report.
  The menu is also the place to open the page with the browser of the system.
  *Open report in browser* uses the browser of the system. If the configuration does not define
  `wetator.xslTemplates`, the ide uses its own copy of the Wetator template (`ReportWriter`).
* Click at the left border of the editor to set a breakpoint. Every run waits before this command, also inside of a
  module; continue with the next command or resume. The breakpoints are lost if the ide is closed.
* The console shows the same output as Wetator started from the command line.
* The git view uses the installed git command, so your credentials and ssh keys are working. New files are not checked
  by default. If there are conflicts after a pull: fix the files in the editor, check them and commit.

The view *Tests* contains only the tests, the configurations and the folders with at least one of them. The output of the
test runs (`wetator.outputDir`) is not visible there. *All files* shows everything. Files that are not a text (and html
files) are opened with the application of the system.

## Structure

| Package            | Content                                                                            |
|--------------------|------------------------------------------------------------------------------------|
| `ide.language`     | parser with positions, validation, command catalog; no ui code                     |
| `ide.editor`       | the editor based on RSyntaxTextArea                                                |
| `ide.runner`       | the engine runs in a separate process, `WetatorRunner` is the main class of it     |
| `ide.git`          | git support                                                                        |
| `ide.browser`      | the preview based on JCEF                                                          |
| `ide.theme`        | the icons and the look; all colors are in `theme/FlatLightLaf.properties`          |
| `ide.ui`           | the main window                                                                    |

The step mode is implemented by `StepController` and `RunnerProgressListener`; the listener blocks in
`executeCommandStart()`. The engine is not changed. Two things to know:

* JavaScript timers of the page are still running while the test is waiting.
* While waiting, the engine holds the lock for its progress listeners. A page that logs something from a timer (e.g. an
  alert) blocks until the next step.

The supported properties are listed in `ConfigProperty`; the engine does not provide this information, so new properties
have to be added there.

If the engine gets a step mode of its own, `StepController` is the place to connect it.
