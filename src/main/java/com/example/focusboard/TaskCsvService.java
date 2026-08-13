package com.example.focusboard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class TaskCsvService {

    void exportTasks(Path destination, List<Task> tasks) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("title,priority,completed");
        for (Task task : tasks) {
            lines.add(csv(task.getTitle()) + "," + task.getPriority().name() + "," + task.isCompleted());
        }
        Files.write(destination, lines, StandardCharsets.UTF_8);
    }

    List<Task> importTasks(Path source) throws IOException {
        List<String> lines = Files.readAllLines(source, StandardCharsets.UTF_8);
        List<Task> tasks = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            List<String> columns = parseCsvLine(lines.get(index));
            if (columns.size() != 3) {
                throw new IllegalArgumentException("Invalid CSV at line " + (index + 1));
            }
            Task task = new Task(columns.get(0), Priority.valueOf(columns.get(1).toUpperCase()));
            task.setCompleted(Boolean.parseBoolean(columns.get(2)));
            tasks.add(task);
        }
        return tasks;
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    value.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == ',' && !quoted) {
                values.add(value.toString());
                value.setLength(0);
            } else {
                value.append(current);
            }
        }
        values.add(value.toString());
        return values;
    }
}
