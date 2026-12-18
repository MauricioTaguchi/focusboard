package com.example.focusboard;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EventObject;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

public class FocusBoardApp extends JFrame {
    private static final Color BACKGROUND = new Color(246, 247, 249);
    private static final Color SURFACE = Color.WHITE;
    private static final Color BORDER = new Color(229, 231, 235);
    private static final Color TEXT = new Color(31, 41, 55);
    private static final Color MUTED_TEXT = new Color(75, 85, 99);
    private static final Color PRIMARY = new Color(37, 99, 235);

    private final TaskCsvService csvService = new TaskCsvService();
    private final TaskTableModel tableModel = new TaskTableModel();
    private final BoardSession session;
    private final JButton retrySave = new JButton("Retry save");
    private final JTable taskTable = new JTable(tableModel) {
        @Override
        public boolean editCellAt(int row, int column, EventObject trigger) {
            // Swing starts editing on mouse press, before the double-click listener runs.
            // A filtered row may already have moved out from under the pointer.
            if (trigger instanceof MouseEvent mouse && mouse.getClickCount() > 1) {
                return false;
            }
            return super.editCellAt(row, column, trigger);
        }
    };
    private final JTextField titleField = new JTextField();
    private final JTextField searchField = new JTextField();
    private final JComboBox<Priority> priorityBox = new JComboBox<>(Priority.values());
    private final JComboBox<FilterMode> filterBox = new JComboBox<>(FilterMode.values());
    private final JLabel totalLabel = new JLabel("0 total");
    private final JLabel activeLabel = new JLabel("0 active");
    private final JLabel completedLabel = new JLabel("0 completed");
    private final JLabel statusLabel = new JLabel("Ready");

    public FocusBoardApp() throws IOException {
        this(new TaskRepository());
    }

    FocusBoardApp(TaskRepository repository) throws IOException {
        super("FocusBoard");
        session = new BoardSession(repository, tableModel);
        configureLookAndFeel();
        configureFrame();
        setContentPane(createContent());
        configureInteractions();
        tableModel.replaceTasks(repository.load());
        statusLabel.setText(tableModel.getTotalCount() == 0 ? "Add a task or import a CSV" : "Loaded saved tasks");
        refreshStats();
        pack();
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new FocusBoardApp().setVisible(true);
            } catch (IOException exception) {
                JOptionPane.showMessageDialog(null, exception.getMessage(), "Cannot load tasks", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void configureFrame() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                requestClose();
            }
        });
        setMinimumSize(new Dimension(920, 600));
    }

    private JPanel createContent() {
        JPanel root = new JPanel(new BorderLayout(18, 18));
        root.setBorder(new EmptyBorder(18, 18, 18, 18));
        root.setBackground(BACKGROUND);

        root.add(createHeader(), BorderLayout.NORTH);
        root.add(createMainPanel(), BorderLayout.CENTER);
        root.add(createStatsPanel(), BorderLayout.SOUTH);

        return root;
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(8, 4));
        header.setOpaque(false);

        JLabel title = new JLabel("FocusBoard");
        title.setFont(new Font("Segoe UI", Font.BOLD, 30));
        title.setForeground(TEXT);

        JLabel subtitle = new JLabel("Search by title or priority. Double-click a task to change its status.");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        subtitle.setForeground(MUTED_TEXT);

        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);
        return header;
    }

    private JPanel createMainPanel() {
        JPanel main = new JPanel(new BorderLayout(16, 0));
        main.setOpaque(false);

        JScrollPane sidebar = new JScrollPane(createFormPanel(),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sidebar.setBorder(null);
        sidebar.getVerticalScrollBar().setUnitIncrement(18);
        sidebar.setPreferredSize(new Dimension(260, sidebar.getPreferredSize().height));
        main.add(sidebar, BorderLayout.WEST);
        main.add(createTablePanel(), BorderLayout.CENTER);
        return main;
    }

    private JPanel createFormPanel() {
        JPanel form = new JPanel(new GridBagLayout());
        titleField.setColumns(12);
        titleField.getAccessibleContext().setAccessibleName("Task title");
        form.setBackground(SURFACE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(18, 18, 18, 18)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 6, 0);
        gbc.weightx = 1;

        JLabel formTitle = new JLabel("New Task");
        formTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        formTitle.setForeground(TEXT);
        addFormRow(form, formTitle, gbc);

        addFormRow(form, createFieldLabel("Task title"), gbc);
        titleField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        addFormRow(form, titleField, gbc);

        addFormRow(form, createFieldLabel("Priority"), gbc);
        priorityBox.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        addFormRow(form, priorityBox, gbc);

        JButton addButton = createPrimaryButton("Add Task");
        addButton.addActionListener(this::addTask);
        addFormRow(form, addButton, gbc);

        JButton completeButton = createSecondaryButton("Toggle Complete");
        completeButton.addActionListener(this::toggleSelectedTask);
        addFormRow(form, completeButton, gbc);

        JButton clearCompletedButton = createSecondaryButton("Clear Completed");
        clearCompletedButton.addActionListener(this::clearCompletedTasks);
        addFormRow(form, clearCompletedButton, gbc);

        JButton importButton = createSecondaryButton("Import CSV");
        importButton.addActionListener(this::importCsv);
        addFormRow(form, importButton, gbc);

        JButton exportButton = createSecondaryButton("Export CSV");
        exportButton.addActionListener(this::exportCsv);
        addFormRow(form, exportButton, gbc);

        JButton deleteButton = createDangerButton("Delete Selected");
        deleteButton.addActionListener(this::deleteSelectedTask);
        addFormRow(form, deleteButton, gbc);

        JPanel spacer = new JPanel();
        spacer.setOpaque(false);
        gbc.weighty = 1;
        form.add(spacer, gbc);

        return form;
    }

    private JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        label.setForeground(MUTED_TEXT);
        return label;
    }

    private void addFormRow(JPanel panel, Component component, GridBagConstraints gbc) {
        gbc.gridy++;
        panel.add(component, gbc);
    }

    private JPanel createTablePanel() {
        JPanel tablePanel = new JPanel(new BorderLayout(0, 12));
        tablePanel.setOpaque(false);

        tablePanel.add(createTableControls(), BorderLayout.NORTH);
        tablePanel.add(createTaskTable(), BorderLayout.CENTER);
        return tablePanel;
    }

    private JPanel createTableControls() {
        JPanel controls = new JPanel(new BorderLayout());
        controls.setOpaque(false);

        JLabel taskListLabel = new JLabel("Task List");
        taskListLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        taskListLabel.setForeground(TEXT);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filterPanel.setOpaque(false);

        searchField.setPreferredSize(new Dimension(190, 30));
        searchField.getAccessibleContext().setAccessibleName("Search tasks");
        searchField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        searchField.putClientProperty("JTextField.placeholderText", "Search tasks");

        filterBox.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        filterBox.getAccessibleContext().setAccessibleName("Filter tasks");

        filterPanel.add(searchField);
        filterPanel.add(filterBox);

        controls.add(taskListLabel, BorderLayout.WEST);
        controls.add(filterPanel, BorderLayout.EAST);
        return controls;
    }

    private JScrollPane createTaskTable() {
        taskTable.setRowHeight(36);
        taskTable.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        taskTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        taskTable.getTableHeader().setBackground(new Color(243, 244, 246));
        taskTable.getTableHeader().setForeground(new Color(55, 65, 81));
        taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        taskTable.setFillsViewportHeight(true);
        taskTable.setDefaultRenderer(Object.class, new TaskCellRenderer());
        taskTable.getColumnModel().getColumn(0).setPreferredWidth(60);
        taskTable.getColumnModel().getColumn(1).setPreferredWidth(390);
        taskTable.getColumnModel().getColumn(2).setPreferredWidth(110);
        taskTable.getColumnModel().getColumn(3).setPreferredWidth(110);

        taskTable.setPreferredScrollableViewportSize(new Dimension(600, 370));
        JScrollPane scrollPane = new JScrollPane(taskTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER));
        return scrollPane;
    }

    private JPanel createStatsPanel() {
        JPanel stats = new JPanel(new GridBagLayout());
        stats.setBackground(SURFACE);
        stats.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(14, 16, 14, 16)
        ));

        addStat(stats, totalLabel, 0);
        addStat(stats, activeLabel, 1);
        addStat(stats, completedLabel, 2);

        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        statusLabel.setForeground(MUTED_TEXT);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 3;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        stats.add(statusLabel, gbc);

        gbc.gridx = 4;
        gbc.weightx = 0;
        gbc.insets = new Insets(0, 10, 0, 0);
        retrySave.setVisible(false);
        retrySave.addActionListener(event -> persistTasks("Saved locally"));
        stats.add(retrySave, gbc);

        return stats;
    }

    private void addStat(JPanel stats, JLabel label, int column) {
        label.setFont(new Font("Segoe UI", Font.BOLD, 15));
        label.setHorizontalAlignment(SwingConstants.LEFT);
        label.setForeground(TEXT);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = column;
        gbc.gridy = 0;
        gbc.weightx = column == 0 ? 0.7 : 0.8;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        stats.add(label, gbc);
    }

    private JButton createPrimaryButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(PRIMARY);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI", Font.BOLD, 14));
        return button;
    }

    private JButton createSecondaryButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(new Color(229, 231, 235));
        button.setForeground(TEXT);
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI", Font.BOLD, 14));
        return button;
    }

    private JButton createDangerButton(String text) {
        JButton button = createSecondaryButton(text);
        button.setForeground(new Color(185, 28, 28));
        return button;
    }

    private void configureInteractions() {
        titleField.addActionListener(this::addTask);

        filterBox.addActionListener(event -> {
            tableModel.setFilter((FilterMode) filterBox.getSelectedItem());
            refreshStats();
        });

        searchField.addActionListener(event -> applySearch());
        searchField.getDocument().addDocumentListener(new SimpleDocumentListener(this::applySearch));

        taskTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(event)) {
                    return;
                }
                int row = taskTable.rowAtPoint(event.getPoint());
                int column = taskTable.columnAtPoint(event.getPoint());
                if (row >= 0 && column >= 0 && taskTable.convertColumnIndexToModel(column) != 0) {
                    tableModel.toggleComplete(taskTable.convertRowIndexToModel(row));
                }
            }
        });

        tableModel.setOnTasksChanged(() -> {
            persistTasks("Saved locally");
            refreshStats();
        });
    }

    private void applySearch() {
        tableModel.setSearchQuery(searchField.getText());
        refreshStats();
    }

    private void addTask(ActionEvent event) {
        Priority priority = (Priority) priorityBox.getSelectedItem();
        Task task;
        try {
            task = new Task(titleField.getText(), priority == null ? Priority.MEDIUM : priority);
        } catch (IllegalArgumentException invalid) {
            JOptionPane.showMessageDialog(this, invalid.getMessage(), "Invalid title", JOptionPane.WARNING_MESSAGE);
            return;
        }

        tableModel.addTask(task);
        titleField.setText("");
        titleField.requestFocusInWindow();
    }

    private void toggleSelectedTask(ActionEvent event) {
        int row = taskTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a task first.", "No Task Selected", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        tableModel.toggleComplete(taskTable.convertRowIndexToModel(row));
    }

    private void clearCompletedTasks(ActionEvent event) {
        int total = tableModel.getCompletedCount();
        if (total == 0) {
            if (!session.hasUnsavedChanges()) {
                statusLabel.setText("No completed tasks to clear");
            }
            return;
        }
        int hidden = total - tableModel.getVisibleCompletedCount();
        String prompt = "Remove " + total + (total == 1 ? " completed task?" : " completed tasks?");
        if (hidden > 0) {
            prompt += "\nHidden by the current filter or search: " + hidden;
        }
        String[] choices = {"Remove", "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, prompt, "Clear completed tasks",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, choices, choices[1]);
        if (choice == 0) {
            tableModel.clearCompleted();
        }
    }

    private void deleteSelectedTask(ActionEvent event) {
        int row = taskTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a task first.", "No Task Selected", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        tableModel.deleteTask(taskTable.convertRowIndexToModel(row));
    }

    private void importCsv(ActionEvent event) {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            List<Task> imported = csvService.importTasks(chooser.getSelectedFile().toPath());
            int current = tableModel.getTotalCount();
            if (current > 0 || session.hasUnsavedChanges()) {
                String prompt = "Replace all tasks, including hidden tasks and unsaved changes?\n"
                        + "Current list: " + current + "     CSV: " + imported.size();
                if (JOptionPane.showConfirmDialog(this, prompt, "Replace tasks",
                        JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
                    return;
                }
            }
            session.importTasks(imported);
            retrySave.setVisible(false);
            statusLabel.setToolTipText(null);
            statusLabel.setText(imported.size() + " tasks imported");
            refreshStats();
        } catch (IOException | IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Import failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportCsv(ActionEvent event) {
        List<Task> tasks = tableModel.getVisibleTasks();
        int total = tableModel.getTotalCount();
        if (tasks.size() < total) {
            String[] choices = {"Visible tasks (" + tasks.size() + ")", "All tasks (" + total + ")", "Cancel"};
            int choice = JOptionPane.showOptionDialog(this,
                    "A filter or search is hiding some tasks. Which tasks should be exported?",
                    "Choose tasks to export", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                    null, choices, choices[2]);
            if (choice == 1) {
                tasks = tableModel.getAllTasks();
            } else if (choice != 0) {
                return;
            }
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("focusboard-tasks.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            Path destination = chooser.getSelectedFile().toPath();
            if (Files.exists(destination) && JOptionPane.showConfirmDialog(this,
                    "Replace " + destination.getFileName() + "?", "Replace CSV",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
                return;
            }
            csvService.exportTasks(destination, tasks);
            statusLabel.setText(session.hasUnsavedChanges() ? "CSV exported. Local save pending" : "Tasks exported");
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Export failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshStats() {
        int total = tableModel.getTotalCount();
        int completed = tableModel.getCompletedCount();
        int active = total - completed;

        totalLabel.setText(total + " total");
        activeLabel.setText(active + " active");
        completedLabel.setText(completed + " completed");
    }

    private void persistTasks(String successMessage) {
        try {
            session.save();
            statusLabel.setToolTipText(null);
            statusLabel.setText(successMessage);
        } catch (IOException exception) {
            statusLabel.setToolTipText(exception.getMessage());
            statusLabel.setText("Unsaved changes");
        }
        retrySave.setVisible(session.hasUnsavedChanges());
    }

    private void requestClose() {
        if (session.hasUnsavedChanges()) {
            String[] choices = {"Keep editing", "Retry save", "Export CSV", "Discard and close"};
            int choice = JOptionPane.showOptionDialog(this,
                    "Changes have not been saved.\n" + statusLabel.getToolTipText(),
                    "Unsaved changes", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                    null, choices, choices[0]);
            if (choice == 1) {
                persistTasks("Saved locally");
                if (session.hasUnsavedChanges()) {
                    JOptionPane.showMessageDialog(this, statusLabel.getToolTipText(), "Save failed",
                            JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } else if (choice == 2) {
                exportCsv(null);
                return;
            } else if (choice != 3) {
                return;
            }
        }
        dispose();
    }

    private void configureLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Swing falls back to the default look and feel.
        }
    }

    private static final class TaskCellRenderer extends DefaultTableCellRenderer {
        TaskCellRenderer() {
            // Treat imported titles as plain text, including those starting with <html>.
            putClientProperty("html.disable", Boolean.TRUE);
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column
        ) {
            Component component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                component.setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 250, 251));
                component.setForeground(TEXT);
            }
            setBorder(new EmptyBorder(0, 10, 0, 10));
            return component;
        }
    }
}
