package com.example.focusboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.table.AbstractTableModel;

public final class TaskTableModel extends AbstractTableModel {
    private final String[] columns = {"Done", "Task", "Priority", "Status"};
    private final List<Task> tasks = new ArrayList<>();
    private List<Task> visibleTasks = List.of();
    private FilterMode filter = FilterMode.ALL;
    private String searchQuery = "";
    private Runnable onTasksChanged = () -> {
    };

    @Override
    public int getRowCount() {
        return visibleTasks.size();
    }

    @Override
    public int getColumnCount() {
        return columns.length;
    }

    @Override
    public String getColumnName(int column) {
        return columns[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return columnIndex == 0 ? Boolean.class : String.class;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == 0;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Task task = visibleTasks.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> task.isCompleted();
            case 1 -> task.getTitle();
            case 2 -> task.getPriority().toString();
            case 3 -> task.isCompleted() ? "Completed" : "Active";
            default -> "";
        };
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int columnIndex) {
        if (columnIndex != 0) {
            return;
        }

        setCompleted(rowIndex, visibleTasks.get(rowIndex), Boolean.TRUE.equals(value));
    }

    private void setCompleted(int rowIndex, Task task, boolean completed) {
        if (completed == task.isCompleted()) {
            return;
        }
        task.setCompleted(completed);
        if (matchesFilter(task)) {
            fireTableRowsUpdated(rowIndex, rowIndex);
        } else {
            refreshVisibleTasks();
            fireTableRowsDeleted(rowIndex, rowIndex);
        }
        notifyTasksChanged();
    }

    public void addTask(Task task) {
        tasks.add(task.copy());
        refreshTable();
        notifyTasksChanged();
    }

    public void toggleComplete(int visibleRow) {
        Task task = visibleTasks.get(visibleRow);
        setCompleted(visibleRow, task, !task.isCompleted());
    }

    public void deleteTask(int visibleRow) {
        Task task = visibleTasks.get(visibleRow);
        tasks.remove(task);
        refreshTable();
        notifyTasksChanged();
    }

    public int clearCompleted() {
        int originalSize = tasks.size();
        tasks.removeIf(Task::isCompleted);
        int removed = originalSize - tasks.size();
        if (removed > 0) {
            refreshTable();
            notifyTasksChanged();
        }
        return removed;
    }

    public void replaceTasks(List<Task> newTasks) {
        List<Task> replacements = newTasks.stream().map(Task::copy).toList();
        tasks.clear();
        tasks.addAll(replacements);
        refreshTable();
    }

    public void setFilter(FilterMode filter) {
        FilterMode next = filter == null ? FilterMode.ALL : filter;
        if (this.filter != next) {
            this.filter = next;
            refreshTable();
        }
    }

    public void setSearchQuery(String searchQuery) {
        String next = searchQuery == null ? "" : searchQuery.strip().toLowerCase(Locale.ENGLISH);
        if (!this.searchQuery.equals(next)) {
            this.searchQuery = next;
            refreshTable();
        }
    }

    public void setOnTasksChanged(Runnable onTasksChanged) {
        this.onTasksChanged = onTasksChanged == null ? () -> {
        } : onTasksChanged;
    }

    public int getTotalCount() {
        return tasks.size();
    }

    public int getCompletedCount() {
        return (int) tasks.stream().filter(Task::isCompleted).count();
    }

    int getVisibleCompletedCount() {
        return (int) visibleTasks.stream().filter(Task::isCompleted).count();
    }

    // Callers can edit an exported snapshot without invalidating the table's filtered rows.
    public List<Task> getAllTasks() {
        List<Task> snapshot = new ArrayList<>(tasks.size());
        tasks.forEach(task -> snapshot.add(task.copy()));
        return snapshot;
    }

    List<Task> getVisibleTasks() {
        return visibleTasks.stream().map(Task::copy).toList();
    }

    private void refreshTable() {
        refreshVisibleTasks();
        fireTableDataChanged();
    }

    private void refreshVisibleTasks() {
        visibleTasks = tasks.stream()
                .filter(this::matchesFilter)
                .filter(this::matchesSearch)
                .toList();
    }

    private boolean matchesFilter(Task task) {
        return filter == FilterMode.ALL
                || filter == FilterMode.ACTIVE && !task.isCompleted()
                || filter == FilterMode.COMPLETED && task.isCompleted();
    }

    private boolean matchesSearch(Task task) {
        if (searchQuery.isBlank()) {
            return true;
        }
        return task.getTitle().toLowerCase(Locale.ENGLISH).contains(searchQuery)
                || task.getPriority().name().toLowerCase(Locale.ENGLISH).contains(searchQuery);
    }

    private void notifyTasksChanged() {
        onTasksChanged.run();
    }
}
