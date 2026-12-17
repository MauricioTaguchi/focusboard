package com.example.focusboard;

import java.util.Locale;
import java.util.Objects;

public final class Task {
    private final String title;
    private final Priority priority;
    private boolean completed;

    public Task(String title, Priority priority) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Task title cannot be empty.");
        }
        this.title = title.trim();
        this.priority = Objects.requireNonNull(priority, "priority");
    }

    static Task fromFields(String title, String priority, String completed) {
        Priority level;
        try {
            level = Priority.valueOf(priority.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Priority must be LOW, MEDIUM or HIGH.", exception);
        }
        Task task = new Task(title, level);
        task.setCompleted(switch (completed.trim().toLowerCase(Locale.ROOT)) {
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
