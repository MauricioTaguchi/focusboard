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
        List<Task> tasks = readTasks(content);
        lastRead = content;
        return tasks;
    }

    private List<Task> readTasks(byte[] content) throws IOException {
        List<Task> tasks = new ArrayList<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(content), StandardCharsets.UTF_8.newDecoder()))) {
            String line;
            int number = 0;
            while ((line = reader.readLine()) != null) {
                number++;
                // Tabs delimit a stored record even when all three fields are empty.
                if (line.isBlank() && line.indexOf('\t') < 0) {
                    continue;
                }
                try {
                    tasks.add(parseLine(line));
                } catch (IllegalArgumentException | CharacterCodingException exception) {
                    throw new IOException("Invalid task on line " + number + " of " + storagePath, exception);
                }
            }
        }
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
            verifyRoundTrip(tasks, content);
            TaskFiles.replace(storagePath, content);
            lastRead = content;
        } catch (OverlappingFileLockException busy) {
            throw new IOException("Another window is saving tasks. Please retry.", busy);
        }
    }

    // Never replace a working board with a file the next session cannot read back.
    private void verifyRoundTrip(List<Task> tasks, byte[] content) throws IOException {
        List<Task> restored = readTasks(content);
        if (restored.size() != tasks.size()) {
            throw new IOException("The saved task count changed during validation.");
        }
        for (int row = 0; row < restored.size(); row++) {
            Task original = tasks.get(row);
            Task copy = restored.get(row);
            if (!original.getTitle().equals(copy.getTitle()) || original.getPriority() != copy.getPriority()
                    || original.isCompleted() != copy.isCompleted()) {
                throw new IOException("Could not preserve task on line " + (row + 1) + ".");
            }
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
