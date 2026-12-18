package com.example.focusboard;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

final class TaskRepository {
    private static final String APP_DIRECTORY = ".focusboard";
    private static final String FILE_NAME = "tasks.tsv";

    private final Path storagePath;
    private byte[] lastRead;

    TaskRepository() {
        this(Path.of(System.getProperty("user.home"), APP_DIRECTORY, FILE_NAME));
    }

    TaskRepository(Path storagePath) {
        this.storagePath = storagePath.toAbsolutePath().normalize();
    }

    List<Task> load() throws IOException {
        byte[] content = readFile();
        if (content == null) {
            lastRead = null;
            return List.of();
        }
        List<Task> tasks = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(content), StandardCharsets.UTF_8.newDecoder()))) {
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
        }
        lastRead = content;
        return tasks;
    }

    private byte[] readFile() throws IOException {
        try {
            return Files.readAllBytes(storagePath);
        } catch (NoSuchFileException missing) {
            return null;
        }
    }

    void save(List<Task> tasks) throws IOException {
        Files.createDirectories(storagePath.getParent());
        // Lock a separate file: the board itself is replaced on each save.
        Path lockPath = storagePath.resolveSibling(storagePath.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException("Another window is saving tasks. Please retry.");
            }
            if (!Arrays.equals(lastRead, readFile())) {
                throw new IOException("The saved list changed in another window. Export your edits and reopen the board.");
            }
            StringBuilder rows = new StringBuilder();
            for (Task task : tasks) {
                rows.append(task.getPriority().name()).append('\t')
                        .append(task.isCompleted()).append('\t')
                        .append(encode(task.getTitle())).append('\n');
            }
            byte[] content = rows.toString().getBytes(StandardCharsets.UTF_8);
            TaskFiles.replace(storagePath, content);
            lastRead = content;
        } catch (OverlappingFileLockException busy) {
            throw new IOException("Another window is saving tasks. Please retry.", busy);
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
