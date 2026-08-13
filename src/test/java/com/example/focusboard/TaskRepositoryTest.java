package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TaskRepositoryTest {

    @TempDir
    Path directory;

    @Test
    void savesAtomicallyAndLoadsUnicodeTitles() throws Exception {
        Path file = directory.resolve("tasks.tsv");
        TaskRepository repository = new TaskRepository(file);
        Task task = new Task("Revisar apresentação ç", Priority.HIGH);
        task.setCompleted(true);

        repository.save(List.of(task));
        List<Task> loaded = repository.load();

        assertThat(loaded).hasSize(1);
        assertThat(loaded.get(0).getTitle()).isEqualTo(task.getTitle());
        assertThat(loaded.get(0).isCompleted()).isTrue();
        assertThat(Files.exists(directory.resolve("tasks.tsv.tmp"))).isFalse();
    }
}
