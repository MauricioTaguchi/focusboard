package com.example.focusboard;

import org.junit.jupiter.api.Test;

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
}
