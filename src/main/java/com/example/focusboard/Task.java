package com.example.focusboard;

import java.util.Locale;
import java.util.Objects;

public final class Task {
    private final String title;
    private final Priority priority;
    private boolean completed;

    public Task(String title, Priority priority) {
        String normalized = title == null ? "" : title.strip();
        if (normalized.isEmpty() || normalized.codePoints().allMatch(Character::isSpaceChar)) {
            throw new IllegalArgumentException("Task title cannot be empty.");
        }
        // Quoted CSV titles may contain tabs and line breaks.
        if (title.codePoints().anyMatch(Task::invalidCharacter)) {
            throw new IllegalArgumentException("Task title contains an invalid character.");
        }
        this.title = normalized;
        this.priority = Objects.requireNonNull(priority, "priority");
    }

    private static boolean invalidCharacter(int codePoint) {
        return Character.getType(codePoint) == Character.SURROGATE
                || Character.isISOControl(codePoint) && codePoint != '\t' && codePoint != '\r' && codePoint != '\n';
    }

    private Task(Task original) {
        title = original.title;
        priority = original.priority;
        completed = original.completed;
    }

    Task copy() {
        return new Task(this);
    }

    static Task fromFields(String title, String priority, String completed) {
        Priority level;
        try {
            level = Priority.valueOf(priority.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Priority must be LOW, MEDIUM or HIGH.", exception);
        }
        Task task = new Task(title, level);
        task.setCompleted(switch (completed.strip().toLowerCase(Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("Completed must be true or false.");
        });
        return task;
    }

    public String getTitle() {
        return title;
    }

    public Priority getPriority() {
        return priority;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public void toggleCompleted() {
        completed = !completed;
    }
}
