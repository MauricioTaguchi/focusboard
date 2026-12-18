package com.example.focusboard;

import java.io.IOException;
import java.util.List;

/** A failed write leaves the edits in the model until the user retries or exports. */
final class BoardSession {
    private final TaskRepository repository;
    private final TaskTableModel model;
    private boolean unsaved;

    BoardSession(TaskRepository repository, TaskTableModel model) {
        this.repository = repository;
        this.model = model;
    }

    boolean hasUnsavedChanges() {
        return unsaved;
    }

    void save() throws IOException {
        unsaved = true;
        repository.save(model.getAllTasks());
        unsaved = false;
    }

    void importTasks(List<Task> tasks) throws IOException {
        repository.save(tasks);
        model.replaceTasks(tasks);
        unsaved = false;
    }
}
