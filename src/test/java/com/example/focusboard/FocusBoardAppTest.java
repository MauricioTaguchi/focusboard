package com.example.focusboard;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIf("hasDisplay")
@Timeout(20)
class FocusBoardAppTest {
    @TempDir Path directory;
    private Path board;
    private FocusBoardApp app;
    private JTable table;

    static boolean hasDisplay() {
        return !GraphicsEnvironment.isHeadless();
    }

    @BeforeEach
    void openBoard() throws Exception {
        board = directory.resolve("tasks.tsv");
        var repository = new TaskRepository(board);
        repository.save(List.of(new Task("A", Priority.HIGH), new Task("B", Priority.LOW),
                new Task("C", Priority.MEDIUM)));
        SwingUtilities.invokeAndWait(() -> {
            try {
                app = new FocusBoardApp(repository);
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            app.setVisible(true);
            table = find(app, JTable.class, component -> true);
        });
    }

    @AfterEach
    void closeBoard() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            if (app != null) {
                app.dispose();
            }
        });
    }

    @ParameterizedTest(name = "{0}, column {1}, {2} click(s), moved column = {3}")
    @CsvSource({
            "ACTIVE, 0, 1, false",
            "ACTIVE, 0, 2, false",
            "ALL,    0, 2, false",
            "ACTIVE, 1, 2, false",
            "ACTIVE, 1, 2, true",
            "ACTIVE, 0, 2, true"
    })
    void oneGestureUpdatesOnlyTheFirstTask(FilterMode filter, int column, int clicks, boolean reorder)
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            setFilter(filter);
            if (reorder) {
                table.getColumnModel().moveColumn(1, 0);
            }
            clickCell(0, column, clicks);
            if (filter == FilterMode.ACTIVE) {
                assertThat(table.getRowCount()).isEqualTo(2);
                assertThat(table.getValueAt(0, table.convertColumnIndexToView(1))).isEqualTo("B");
            }
            app.dispatchEvent(new WindowEvent(app, WindowEvent.WINDOW_CLOSING));
            assertThat(app.isDisplayable()).isFalse();
        });
        assertThat(new TaskRepository(board).load()).extracting(Task::isCompleted)
                .containsExactly(true, false, false);
    }

    @Test
    void titlesThatLookLikeMarkupAreDisplayedAsPlainText() throws Exception {
        String title = "<html><b>Check deposits</b></html>";
        SwingUtilities.invokeAndWait(() -> {
            JTextField input = text("Task title");
            input.setText(title);
            input.postActionEvent();
            int row = table.getRowCount() - 1;
            int column = table.convertColumnIndexToView(1);
            JLabel label = (JLabel) table.prepareRenderer(table.getCellRenderer(row, column), row, column);
            assertThat(label.getText()).isEqualTo(title);
            assertThat(label.getClientProperty(BasicHTML.propertyKey)).isNull();
        });
        assertThat(new TaskRepository(board).load().get(3).getTitle()).isEqualTo(title);
    }

    @Test
    void hiddenCompletedTasksAreCountedAndCancellationLeavesTheFileUntouched() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            clickCell(0, 0, 1);
            clickCell(1, 0, 1);
            text("Search tasks").setText("A");
            assertThat(table.getRowCount()).isOne();
        });
        byte[] original = Files.readAllBytes(board);
        SwingUtilities.invokeAndWait(() -> {
            JOptionPane prompt = answerDialog("Clear Completed", "Cancel");
            assertThat(prompt.getMessage().toString()).contains("Remove 2 completed tasks?", "search: 1");
            assertThat(prompt.getInitialValue()).isEqualTo("Cancel");
            assertThat(table.getRowCount()).isOne();
        });
        assertThat(Files.readAllBytes(board)).isEqualTo(original);
        SwingUtilities.invokeAndWait(() -> {
            answerDialog("Clear Completed", "Remove");
            text("Search tasks").setText("");
            assertThat(table.getRowCount()).isOne();
            press("Clear Completed");
        });
        assertThat(new TaskRepository(board).load()).extracting(Task::getTitle).containsExactly("C");
    }

    @Test
    void retryAfterALockedSavePersistsOnlyTheIntendedTask() throws Exception {
        byte[] original = Files.readAllBytes(board);
        try (FileChannel channel = FileChannel.open(directory.resolve("tasks.tsv.lock"), StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            assertThat(lock.isValid()).isTrue();
            SwingUtilities.invokeAndWait(() -> {
                setFilter(FilterMode.ACTIVE);
                clickCell(0, 0, 2);
                assertThat(table.getRowCount()).isEqualTo(2);
                assertThat(find(app, JButton.class, button -> "Retry save".equals(button.getText())).isVisible())
                        .isTrue();
            });
            assertThat(Files.readAllBytes(board)).isEqualTo(original);
        }
        SwingUtilities.invokeAndWait(() -> {
            press("Retry save");
            app.dispatchEvent(new WindowEvent(app, WindowEvent.WINDOW_CLOSING));
            assertThat(app.isDisplayable()).isFalse();
        });
        assertThat(new TaskRepository(board).load()).extracting(Task::isCompleted).containsExactly(true, false, false);
    }

    @Test
    void invalidInputIsRecoverableAndTheNextTaskCanBeEditedAndDeleted() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextField title = text("Task title");
            title.setText("A\u001bB");
            assertThat(answerDialog("Add Task", JOptionPane.OK_OPTION).getMessage().toString())
                    .contains("invalid character");
            assertThat(table.getRowCount()).isEqualTo(3);
            title.setText(" New task ");
            title.postActionEvent();
            assertThat(table.getValueAt(3, 1)).isEqualTo("New task");
            table.setRowSelectionInterval(3, 3);
            press("Toggle Complete");
            setFilter(FilterMode.COMPLETED);
            assertThat(table.getRowCount()).isOne();
            table.setRowSelectionInterval(0, 0);
            press("Delete Selected");
            assertThat(table.getRowCount()).isZero();
        });
        assertThat(new TaskRepository(board).load()).extracting(Task::getTitle).containsExactly("A", "B", "C");
    }

    // Deliver the full Swing event sequence at the same coordinates, even if a row disappears.
    private void clickCell(int row, int modelColumn, int count) {
        Rectangle cell = table.getCellRect(row, table.convertColumnIndexToView(modelColumn), false);
        for (int number = 1; number <= count; number++) {
            for (int id : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
                int modifiers = id == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1_DOWN_MASK : 0;
                table.dispatchEvent(new MouseEvent(table, id, System.currentTimeMillis(), modifiers,
                        (int) cell.getCenterX(), (int) cell.getCenterY(), number, false, MouseEvent.BUTTON1));
            }
        }
    }

    private void setFilter(FilterMode filter) {
        find(app, JComboBox.class, box -> box.getItemAt(0) instanceof FilterMode).setSelectedItem(filter);
    }

    private JTextField text(String label) {
        return find(app, JTextField.class, field -> label.equals(field.getAccessibleContext().getAccessibleName()));
    }

    private void press(String action) {
        find(app, JButton.class, button -> action.equals(button.getText())).doClick(0);
    }

    private JOptionPane answerDialog(String action, Object choice) {
        // A modal dialog runs a nested event loop on the same Swing thread.
        var answer = new JOptionPane[1];
        SwingUtilities.invokeLater(() -> {
            for (Window child : app.getOwnedWindows()) {
                if (child instanceof JDialog dialog && dialog.isShowing()) {
                    try {
                        answer[0] = find(dialog, JOptionPane.class, component -> true);
                        answer[0].setValue(choice);
                    } finally {
                        dialog.dispose();
                    }
                    break;
                }
            }
        });
        press(action);
        assertThat(answer[0]).as("dialog for %s", action).isNotNull();
        return answer[0];
    }

    private static <T extends Component> T find(Container root, Class<T> type, Predicate<T> match) {
        return components(root).filter(type::isInstance).map(type::cast).filter(match).findFirst()
                .orElseThrow(() -> new AssertionError("Missing " + type.getSimpleName()));
    }

    private static Stream<Component> components(Component root) {
        if (root instanceof Container container) {
            return Stream.concat(Stream.of(root),
                    Stream.of(container.getComponents()).flatMap(FocusBoardAppTest::components));
        }
        return Stream.of(root);
    }
}
