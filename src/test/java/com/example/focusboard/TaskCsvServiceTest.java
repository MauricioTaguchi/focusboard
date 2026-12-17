package com.example.focusboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void readsUtf8WithBomAndQuotedColumns() throws Exception {
        Path file = directory.resolve("tasks.csv");
        Files.writeString(file, "\uFEFF\"title\",\"priority\",\"completed\"\r\n"
                + "\"Revisar, ajustar e \"\"fechar\"\"\",high,TRUE\r\n");

        List<Task> imported = new TaskCsvService().importTasks(file);

        assertThat(imported).singleElement().satisfies(task -> {
            assertThat(task.getTitle()).isEqualTo("Revisar, ajustar e \"fechar\"");
            assertThat(task.getPriority()).isEqualTo(Priority.HIGH);
            assertThat(task.isCompleted()).isTrue();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Buy milk,LOW,false", "title,completed,priority", "label,priority,completed"})
    void rejectsMissingOrMismatchedHeader(String content) throws Exception {
        Path file = directory.resolve("tasks.csv");
        Files.writeString(file, content);
        assertThatThrownBy(() -> new TaskCsvService().importTasks(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("line 1");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Check,HIGH,yes", "Check,UNKNOWN,true", ",MEDIUM,true", "Check,LOW",
            "Check,HIGH,\"true", "B\"ro\"ken,LOW,true", "\"Two\"words,HIGH,true"
    })
    void reportsTheInvalidLineAfterAValidTask(String row) throws Exception {
        Path file = directory.resolve("tasks.csv");
        Files.writeString(file, "title,priority,completed\nValid,LOW,false\n" + row);
        assertThatThrownBy(() -> new TaskCsvService().importTasks(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("line 3");
    }

    @Test
    void sampleFileMatchesTheWalkthrough() throws Exception {
        TaskTableModel model = new TaskTableModel();
        model.replaceTasks(new TaskCsvService().importTasks(Path.of("examples/fechamento.csv")));

        assertThat(model.getTotalCount()).isEqualTo(3);
        assertThat(model.getCompletedCount()).isOne();
        model.setFilter(FilterMode.ACTIVE);
        model.setSearchQuery("high");
        assertThat(model.getRowCount()).isOne();
        assertThat(model.getValueAt(0, 1)).isEqualTo("Conferir os dois depósitos de R$ 240");
        model.setValueAt(true, 0, 0);
        assertThat(model.getRowCount()).isZero();

        model.setFilter(FilterMode.COMPLETED);
        model.setSearchQuery("");
        assertThat(model.getRowCount()).isEqualTo(2);
        assertThat(model.getTotalCount()).isEqualTo(3);
    }
}
