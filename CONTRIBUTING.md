# Contributing to FocusBoard

Run `mvn clean verify` with JDK 17 or newer and Maven 3.9. Swing interaction tests need a display. On Linux, install Xvfb and xauth and run `xvfb-run -a mvn -Djava.awt.headless=false clean verify` to include them on a headless machine. Each test uses a temporary board. To try a change in Swing, run `java -jar target/focusboard-1.0.0.jar`.

## Check a change without touching your tasks

Launch the packaged app with a separate home directory. The command below stores test tasks under `target/manual-check/.focusboard`. The next `mvn clean` removes them.

```bash
java -Duser.home=target/manual-check -jar target/focusboard-1.0.0.jar
```

Use [the sample CSV](examples/fechamento.csv) to try the following cases.

- Select **Active**, search for `high` and check the remaining row. It should disappear from the view while the total stays at three.
- Import the same file again and cancel the replacement. Close and reopen the app with the same home directory. The status change should still be there.
- Move the title column to the left. Double-click a title and check that only that task changes status.
- Hide one completed task with a search and select **Clear Completed**. Check the total and hidden counts. Cancel and verify that both tasks are still present before confirming removal.

## Before opening a pull request

Keep Swing labels and messages in English. Put filtering changes in `TaskTableModel`, CSV parsing in `TaskCsvService` and local storage changes in `TaskRepository`. Add a regression test for the case you fixed under [src/test](src/test/java/com/example/focusboard). Use JUnit’s `@TempDir` for file tests.

Describe the input, what happened and what should happen after the change. For a layout change, include a screenshot with sample data and the operating system you used.
