package com.example.focusboard;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

final class TaskRepository {
    private static final String APP_DIRECTORY = ".focusboard";
    private static final String FILE_NAME = "tasks.tsv";

    private final Path storagePath;

    TaskRepository() {
        this(Path.of(System.getProperty("user.home"), APP_DIRECTORY, FILE_NAME));
    }

    TaskRepository(Path storagePath) {
        this.storagePath = storagePath;
    }

    List<Task> load() throws IOException {
        List<Task> tasks = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(storagePath, StandardCharsets.UTF_8)) {
            String line;
            int number = 0;
            while ((line = reader.readLine()) != null) {
                number++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    tasks.add(parseLine(line));
                } catch (IllegalArgumentException | CharacterCodingException exception) {
                    throw new IOException("Invalid task on line " + number + " of " + storagePath, exception);
                }
            }
        } catch (NoSuchFileException missing) {
            return List.of();
        }
        return tasks;
    }

    void save(List<Task> tasks) throws IOException {
        Files.createDirectories(storagePath.getParent());
        Path temporaryPath = storagePath.resolveSibling(storagePath.getFileName() + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(temporaryPath, StandardCharsets.UTF_8)) {
            for (Task task : tasks) {
                writer.write(task.getPriority().name());
                writer.write('\t');
                writer.write(Boolean.toString(task.isCompleted()));
                writer.write('\t');
                writer.write(encode(task.getTitle()));
                writer.newLine();
            }
        }
        try {
            Files.move(temporaryPath, storagePath,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(temporaryPath, storagePath, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private Task parseLine(String line) throws CharacterCodingException {
        String[] parts = line.split("\t", 3);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Expected three task fields.");
        }
        return Task.fromFields(decode(parts[2]), parts[0], parts[1]);
    }

    private String encode(String value) {
        return Base64.getUrlEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String value) throws CharacterCodingException {
        byte[] decoded = Base64.getUrlDecoder().decode(value);
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(decoded)).toString();
    }
}
