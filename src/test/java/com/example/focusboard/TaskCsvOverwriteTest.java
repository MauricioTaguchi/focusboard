package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

class TaskCsvOverwriteTest {

    @Test
    void exportingCsvToTheBoardStoragePathPreservesTheOriginalTasks(@TempDir Path home) throws IOException {
        Path storage = home.resolve(".focusboard/tasks.tsv");
        var repository = new TaskRepository(storage);
        repository.save(List.of(new Task("Conferir depósitos", Priority.HIGH)));
        String original = Files.readString(storage);
        List<Task> tasks = repository.load();

        Throwable rejection = catchThrowable(() -> new TaskCsvService().exportTasks(storage, tasks));

        assertAll(
                () -> assertThat(rejection).isInstanceOfAny(IOException.class, IllegalArgumentException.class),
                () -> assertThat(Files.readString(storage)).isEqualTo(original),
                () -> assertThat(repository.load()).extracting(Task::getTitle).containsExactly("Conferir depósitos")
        );
    }
}
