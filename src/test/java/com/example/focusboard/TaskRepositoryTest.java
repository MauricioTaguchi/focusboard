package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void preservesAnEmptyBoardWhenReopened() throws Exception {
        Path file = directory.resolve("tasks.tsv");
        TaskRepository repository = new TaskRepository(file);
        assertThat(repository.load()).isEmpty();
        assertThat(file).doesNotExist();
        repository.save(List.of(new Task("Temporary task", Priority.HIGH)));
        repository.save(List.of());
        assertThat(new TaskRepository(file).load()).isEmpty();
        assertThat(file).isEmptyFile();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "HIGH\tmaybe\tVGFzaw==", "HIGH\ttrue", "HIGH\ttrue\t!", "HIGH\ttrue\t_w==", "\t\t", " \t \t "
    })
    void refusesToLoadOnlyTheValidPartOfADamagedFile(String invalidLine) throws Exception {
        Path file = directory.resolve("tasks.tsv");
        String original = "LOW\tfalse\tVGFzaw==\n" + invalidLine + "\n";
        Files.writeString(file, original);
        assertThatThrownBy(() -> new TaskRepository(file).load())
                .isInstanceOf(IOException.class)
                .hasMessageContaining("line 2");
        assertThat(Files.readString(file)).isEqualTo(original);
    }
}
