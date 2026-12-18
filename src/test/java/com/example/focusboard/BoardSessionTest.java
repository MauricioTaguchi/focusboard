package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoardSessionTest {
    @TempDir
    Path directory;

    private Task task(String title) {
        return new Task(title, Priority.MEDIUM);
    }

    @Test
    void twoWindowsStartingWithNoTasksCannotOverwriteEachOther() throws IOException {
        Path file = directory.resolve("tasks.tsv");
        TaskRepository first = new TaskRepository(file);
        TaskRepository second = new TaskRepository(file);
        first.load();
        second.load();

        first.save(List.of(task("Primeira versão")));
        assertThatThrownBy(() -> second.save(List.of(task("Outra versão"))))
                .isInstanceOf(IOException.class).hasMessageContaining("changed");
        assertThat(second.load()).extracting(Task::getTitle).containsExactly("Primeira versão");
        second.save(List.of(task("Versão atualizada")));
        assertThatThrownBy(() -> first.save(List.of())).isInstanceOf(IOException.class);
        assertThat(first.load()).extracting(Task::getTitle).containsExactly("Versão atualizada");
    }

    @Test
    void failedSaveAndImportKeepTheLocalEditsForRetry() throws IOException {
        Path file = directory.resolve("tasks.tsv");
        TaskRepository repository = new TaskRepository(file);
        TaskTableModel model = new TaskTableModel();
        BoardSession session = new BoardSession(repository, model);
        model.addTask(task("Original"));
        session.save();
        model.addTask(task("Pendente"));

        try (FileChannel channel = FileChannel.open(directory.resolve("tasks.tsv.lock"), StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            assertThat(lock.isValid()).isTrue();
            assertThatThrownBy(session::save).isInstanceOf(IOException.class);
            assertThatThrownBy(() -> session.importTasks(List.of(task("Importada"))))
                    .isInstanceOf(IOException.class);
            assertThat(session.hasUnsavedChanges()).isTrue();
            assertThat(model.getAllTasks()).extracting(Task::getTitle).containsExactly("Original", "Pendente");
            assertThat(new TaskRepository(file).load()).extracting(Task::getTitle).containsExactly("Original");
        }
        session.save();
        assertThat(session.hasUnsavedChanges()).isFalse();
        assertThat(repository.load()).extracting(Task::getTitle).containsExactly("Original", "Pendente");
        session.importTasks(List.of(task("Importada")));
        assertThat(model.getAllTasks()).extracting(Task::getTitle).containsExactly("Importada");
        assertThat(repository.load()).extracting(Task::getTitle).containsExactly("Importada");
    }

    @Test
    void deletingTheListInAnotherWindowPreventsAStaleWrite() throws IOException {
        Path file = directory.resolve("tasks.tsv");
        TaskRepository repository = new TaskRepository(file);
        repository.save(List.of(task("Conferir dados")));
        Files.move(file, directory.resolve("backup.tsv"));
        assertThatThrownBy(() -> repository.save(List.of())).isInstanceOf(IOException.class);
        assertThat(file).doesNotExist();
    }

    @Test
    void multilineCsvPreservesCommasAndQuotes() throws IOException {
        Path export = directory.resolve("tarefas.CSV");
        TaskCsvService csv = new TaskCsvService();
        String title = "Verificar \"pendências\",\nvalidar o saldo";
        csv.exportTasks(export, List.of(task(title), task("Revisar")));
        assertThat(csv.importTasks(export)).extracting(Task::getTitle).containsExactly(title, "Revisar");
    }
}
