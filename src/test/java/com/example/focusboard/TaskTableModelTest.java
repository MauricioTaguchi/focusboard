package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import javax.swing.event.TableModelEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class TaskTableModelTest {

    @Test
    void editsAndSearchesRefreshRowsBeforeListenersRun() {
        TaskTableModel model = new TaskTableModel();
        Task a = new Task("A", Priority.HIGH);
        model.replaceTasks(List.of(a, new Task("B", Priority.LOW)));
        model.setFilter(FilterMode.ACTIVE);
        model.setSearchQuery(" HIGH ");
        a.toggleCompleted();
        model.getAllTasks().get(0).toggleCompleted();
        model.getVisibleTasks().get(0).toggleCompleted();
        assertThat(model.getValueAt(0, 0)).isEqualTo(false);

        List<Integer> observedCounts = new ArrayList<>();
        model.addTableModelListener(event -> observedCounts.add(model.getRowCount()));
        model.setSearchQuery("high");
        model.addTask(new Task("C", Priority.HIGH));
        model.toggleComplete(0);
        assertThat(model.getValueAt(0, 1)).isEqualTo("C");
        model.deleteTask(0);
        model.setFilter(FilterMode.COMPLETED);
        assertThat(model.getVisibleCompletedCount()).isOne();
        model.clearCompleted();
        model.setSearchQuery(null);
        model.setFilter(null);
        assertThat(model.getValueAt(0, 1)).isEqualTo("B");
        assertThat(observedCounts).containsExactly(2, 1, 0, 1, 0, 0, 1);
    }

    @Test
    void readingTwentyRowsDoesNotRebuildTenThousandFilteredTasksPerCell() {
        TaskTableModel model = new TaskTableModel();
        model.replaceTasks(IntStream.range(0, 10_000)
                .mapToObj(i -> new Task("Report " + i, Priority.HIGH)).toList());
        model.setFilter(FilterMode.ACTIVE);
        model.setSearchQuery("high");
        assertThat(model.getRowCount()).isEqualTo(10_000);

        // Count allocations on the calling thread, independent of CI timing or available heap.
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        if (bean instanceof com.sun.management.ThreadMXBean memory && memory.isThreadAllocatedMemoryEnabled()) {
            readFirstPage(model);
            long before = memory.getCurrentThreadAllocatedBytes();
            readFirstPage(model);
            assertThat(memory.getCurrentThreadAllocatedBytes() - before).isLessThan(1_000_000L);
        }
        model.setValueAt(true, 0, 0);
        assertThat(model.getRowCount()).isEqualTo(9_999);
        assertThat(model.getValueAt(0, 1)).isEqualTo("Report 1");
    }

    private void readFirstPage(TaskTableModel model) {
        for (int row = 0; row < 20; row++) {
            for (int column = 0; column < 4; column++) {
                model.getValueAt(row, column);
            }
        }
    }

    @Test
    void filtersSearchesAndTracksChanges() {
        TaskTableModel model = new TaskTableModel();
        AtomicInteger changes = new AtomicInteger();
        model.setOnTasksChanged(changes::incrementAndGet);
        model.addTask(new Task("Prepare README", Priority.HIGH));
        model.addTask(new Task("Write tests", Priority.MEDIUM));
        model.toggleComplete(0);

        model.setFilter(FilterMode.COMPLETED);
        assertThat(model.getRowCount()).isEqualTo(1);
        assertThat(model.getValueAt(0, 1)).isEqualTo("Prepare README");

        model.setFilter(FilterMode.ALL);
        model.setSearchQuery("medium");
        assertThat(model.getRowCount()).isEqualTo(1);
        assertThat(changes).hasValue(3);
    }

    @Test
    void deletesAndClearsVisibleTasks() {
        Task completed = new Task("Done", Priority.LOW);
        completed.setCompleted(true);
        TaskTableModel model = new TaskTableModel();
        model.replaceTasks(List.of(completed, new Task("Active", Priority.HIGH)));

        assertThat(model.clearCompleted()).isEqualTo(1);
        model.deleteTask(0);
        assertThat(model.getTotalCount()).isZero();
    }

    @Test
    void checkingAFilteredRowRemovesThatRowFromTheViewOnly() {
        TaskTableModel model = new TaskTableModel();
        model.addTask(new Task("First", Priority.HIGH));
        model.addTask(new Task("Second", Priority.LOW));
        model.setFilter(FilterMode.ACTIVE);
        List<TableModelEvent> events = new ArrayList<>();
        model.addTableModelListener(events::add);

        model.setValueAt(true, 0, 0);

        assertThat(events).singleElement().satisfies(event -> {
            assertThat(event.getType()).isEqualTo(TableModelEvent.DELETE);
            assertThat(event.getFirstRow()).isZero();
            assertThat(event.getLastRow()).isZero();
        });
        assertThat(model.getRowCount()).isOne();
        assertThat(model.getValueAt(0, 1)).isEqualTo("Second");
        assertThat(model.getTotalCount()).isEqualTo(2);
        model.setFilter(FilterMode.COMPLETED);
        assertThat(model.getValueAt(0, 1)).isEqualTo("First");
    }

    @Test
    void filteredExportKeepsHiddenTitlesOutOfTheFile(@TempDir Path folder)
            throws IOException {
        TaskTableModel model = new TaskTableModel();
        model.addTask(new Task("Relatório público", Priority.HIGH));
        model.addTask(new Task("Relatório interno", Priority.HIGH));
        model.addTask(new Task("Recibo pessoal", Priority.LOW));
        model.toggleComplete(1);
        model.setSearchQuery("relatório");
        model.setFilter(FilterMode.ACTIVE);

        TaskCsvService csv = new TaskCsvService();
        var file = folder.resolve("entrega.csv");
        csv.exportTasks(file, model.getVisibleTasks());

        assertThat(csv.importTasks(file)).extracting(Task::getTitle).containsExactly("Relatório público");
        assertThat(model.getAllTasks()).hasSize(3);
    }
}
