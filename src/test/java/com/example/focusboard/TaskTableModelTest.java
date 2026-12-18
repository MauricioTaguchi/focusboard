package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import javax.swing.event.TableModelEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class TaskTableModelTest {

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
