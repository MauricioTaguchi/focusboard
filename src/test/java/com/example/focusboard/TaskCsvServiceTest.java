package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TaskCsvServiceTest {

    @TempDir
    Path directory;

    @Test
    void roundTripsQuotedTitles() throws Exception {
        TaskCsvService service = new TaskCsvService();
        Path file = directory.resolve("tasks.csv");
        Task task = new Task("Planejar, revisar e \"publicar\"", Priority.MEDIUM);

        service.exportTasks(file, List.of(task));
        List<Task> imported = service.importTasks(file);

        assertThat(imported).extracting(Task::getTitle).containsExactly(task.getTitle());
        assertThat(imported).extracting(Task::getPriority).containsExactly(Priority.MEDIUM);
    }
}
