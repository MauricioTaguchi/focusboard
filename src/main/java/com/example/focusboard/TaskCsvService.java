package com.example.focusboard;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class TaskCsvService {
    private static final List<String> HEADER = List.of("title", "priority", "completed");

    void exportTasks(Path destination, List<Task> tasks) throws IOException {
        String name = destination.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".csv") || Files.isSymbolicLink(destination)) {
            throw new IOException("Choose a regular .csv file for the export.");
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.join(",", HEADER));
        for (Task task : tasks) {
            lines.add(csv(task.getTitle()) + "," + task.getPriority().name() + "," + task.isCompleted());
        }
        TaskFiles.replace(destination, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    List<Task> importTasks(Path source) throws IOException {
        List<Task> tasks = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null || !parseCsvLine(header.replaceFirst("^\uFEFF", ""), 1).equals(HEADER)) {
                throw new IllegalArgumentException("Expected title,priority,completed on line 1.");
            }

            String line;
            int number = 1;
            while ((line = reader.readLine()) != null) {
                number++;
                int start = number;
                StringBuilder record = new StringBuilder(line);
                boolean quoted = openQuote(line, false);
                while (quoted) {
                    String continuation = reader.readLine();
                    if (continuation == null) {
                        throw invalidRow(start, "Missing closing quote.");
                    }
                    record.append('\n').append(continuation);
                    number++;
                    quoted = openQuote(continuation, true);
                }
                List<String> columns = parseCsvLine(record.toString(), start);
                if (columns.size() != HEADER.size()) {
                    throw invalidRow(start, "Expected three columns.");
                }
                try {
                    tasks.add(Task.fromFields(columns.get(0), columns.get(1), columns.get(2)));
                } catch (IllegalArgumentException exception) {
                    throw invalidRow(start, exception.getMessage());
                }
            }
        }
        return tasks;
    }

    // A doubled quote toggles twice and leaves the field open.
    private boolean openQuote(String line, boolean open) {
        for (int index = 0; index < line.length(); index++) {
            if (line.charAt(index) == '"') {
                open = !open;
            }
        }
        return open;
    }

    private IllegalArgumentException invalidRow(int number, String reason) {
        return new IllegalArgumentException("Invalid CSV at line " + number + ". " + reason);
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private List<String> parseCsvLine(String line, int number) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        boolean closedQuote = false;
        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (quoted) {
                if (current != '"') {
                    value.append(current);
                } else if (index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    value.append('"');
                    index++;
                } else {
                    quoted = false;
                    closedQuote = true;
                }
            } else if (current == ',') {
                values.add(value.toString());
                value.setLength(0);
                closedQuote = false;
            } else if (closedQuote) {
                throw invalidRow(number, "Expected a comma after the closing quote.");
            } else if (current == '"') {
                if (!value.isEmpty()) {
                    throw invalidRow(number, "Unexpected quote in an unquoted field.");
                }
                quoted = true;
            } else {
                value.append(current);
            }
        }
        if (quoted) {
            throw invalidRow(number, "Missing closing quote.");
        }
        values.add(value.toString());
        return values;
    }
}
