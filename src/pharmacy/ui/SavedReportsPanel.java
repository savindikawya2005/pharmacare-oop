package pharmacy.ui;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateReportException;
import pharmacy.error.InvalidInputException;
import pharmacy.model.ReportType;
import pharmacy.model.SavedReport;
import pharmacy.reports.ReportCheck;
import pharmacy.reports.ReportManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

// Tab 5: CRUD & Search/Filter for saved report presets, plus one-click execution.
public class SavedReportsPanel extends JPanel {

    public interface PresetRunHandler {
        void onRunPreset(SavedReport preset);
    }

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ReportManager reportManager;
    private final PresetRunHandler runHandler;

    // Filter controls
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<String> typeFilterBox = new JComboBox<>(
            new String[] { "ALL", "SALES", "INVENTORY", "PURCHASE" });
    private final JComboBox<String> statusFilterBox = new JComboBox<>(
            new String[] { "ALL", "ACTIVE", "INACTIVE" });
    private final JLabel summaryLabel = new JLabel(" ");

    // Table
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Code", "Title", "Type", "Date Range", "Filters",
                    "Created By", "Last Run", "Status" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable presetTable = new JTable(tableModel);

    // Form fields
    private final JTextField codeField = new JTextField();
    private final JTextField titleField = new JTextField();
    private final JComboBox<ReportType> typeBox = new JComboBox<>(ReportType.values());
    private final JTextField dateFromField = new JTextField();
    private final JTextField dateToField = new JTextField();
    private final JTextField filterSummaryField = new JTextField();
    private final JTextField notesField = new JTextField();

    private ArrayList<SavedReport> currentList = new ArrayList<>();
    private int selectedReportId = -1;
    private boolean selectedActive = true;

    public SavedReportsPanel(ReportManager reportManager, PresetRunHandler runHandler) {
        this.reportManager = reportManager;
        this.runHandler = runHandler;

        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        buildLayout();
        loadPresets();
    }

    private void buildLayout() {
        // Top search & filter bar
        JPanel topPanel = new JPanel(new BorderLayout(6, 4));
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Type:"));
        filterBar.add(typeFilterBox);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusFilterBox);

        JButton filterBtn = new JButton("Filter");
        JButton resetBtn = new JButton("Reset");
        JButton runBtn = new JButton("Run Selected Preset");
        runBtn.setForeground(new Color(22, 95, 145));

        filterBtn.addActionListener(e -> loadPresets());
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            typeFilterBox.setSelectedIndex(0);
            statusFilterBox.setSelectedIndex(0);
            loadPresets();
        });
        runBtn.addActionListener(e -> runSelectedPreset());

        filterBar.add(filterBtn);
        filterBar.add(resetBtn);
        filterBar.add(runBtn);

        topPanel.add(filterBar, BorderLayout.NORTH);
        topPanel.add(summaryLabel, BorderLayout.SOUTH);

        // Center table
        presetTable.setRowHeight(24);
        presetTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        presetTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        presetTable.getColumnModel().getColumn(1).setPreferredWidth(100);
        presetTable.getColumnModel().getColumn(2).setPreferredWidth(210);
        presetTable.getColumnModel().getColumn(4).setPreferredWidth(160);
        presetTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                populateFormFromSelection();
            }
        });

        // Bottom CRUD form
        JPanel formPanel = new JPanel(new BorderLayout(8, 8));
        formPanel.setBorder(BorderFactory.createTitledBorder("Saved Report Preset Details"));

        JPanel fieldsGrid = new JPanel(new GridLayout(4, 4, 8, 6));
        fieldsGrid.add(new JLabel("Report Code:*"));
        fieldsGrid.add(codeField);
        fieldsGrid.add(new JLabel("Title:*"));
        fieldsGrid.add(titleField);

        fieldsGrid.add(new JLabel("Report Type:*"));
        fieldsGrid.add(typeBox);
        fieldsGrid.add(new JLabel("Filter Criteria:"));
        fieldsGrid.add(filterSummaryField);

        fieldsGrid.add(new JLabel("Date From (yyyy-MM-dd):"));
        fieldsGrid.add(dateFromField);
        fieldsGrid.add(new JLabel("Date To (yyyy-MM-dd):"));
        fieldsGrid.add(dateToField);

        fieldsGrid.add(new JLabel("Notes:"));
        fieldsGrid.add(notesField);
        fieldsGrid.add(new JLabel(" "));
        fieldsGrid.add(new JLabel(" "));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        JButton addBtn = new JButton("Save New Preset");
        JButton updateBtn = new JButton("Update Preset");
        JButton toggleBtn = new JButton("Activate / Deactivate");
        JButton deleteBtn = new JButton("Delete Preset");
        JButton clearBtn = new JButton("Clear");

        addBtn.addActionListener(e -> handleAdd());
        updateBtn.addActionListener(e -> handleUpdate());
        toggleBtn.addActionListener(e -> handleToggleActive());
        deleteBtn.addActionListener(e -> handleDelete());
        clearBtn.addActionListener(e -> clearForm());

        actions.add(addBtn);
        actions.add(updateBtn);
        actions.add(toggleBtn);
        actions.add(deleteBtn);
        actions.add(clearBtn);

        formPanel.add(fieldsGrid, BorderLayout.CENTER);
        formPanel.add(actions, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(presetTable), BorderLayout.CENTER);
        add(formPanel, BorderLayout.SOUTH);
    }

    public void prefillFromReportTab(ReportType type, LocalDate from, LocalDate to,
                                     String filterSummary, String suggestedTitle) {
        clearForm();
        codeField.setText("RPT-" + type.name().substring(0, 3) + "-" + (100 + (int) (Math.random() * 899)));
        titleField.setText(suggestedTitle);
        typeBox.setSelectedItem(type);
        dateFromField.setText(from != null ? from.toString() : "");
        dateToField.setText(to != null ? to.toString() : "");
        filterSummaryField.setText(filterSummary != null ? filterSummary : "");
        notesField.setText("Saved from " + type.getLabel() + " tab");
    }

    public void loadPresets() {
        try {
            String keyword = searchField.getText();
            String type = (String) typeFilterBox.getSelectedItem();
            String status = (String) statusFilterBox.getSelectedItem();

            currentList = reportManager.findSavedReports(keyword, type, status);
            tableModel.setRowCount(0);

            int activeCount = 0;
            for (SavedReport r : currentList) {
                if (r.isActive()) {
                    activeCount++;
                }
                tableModel.addRow(new Object[] {
                        r.getReportId(),
                        r.getReportCode(),
                        r.getTitle(),
                        r.getReportType().name(),
                        r.getDateRangeDisplay(),
                        r.getFilterSummary() != null ? r.getFilterSummary() : "-",
                        r.getCreatedBy(),
                        r.getLastRunAt() != null ? r.getLastRunAt().format(TIME_FMT) : "Never",
                        r.isActive() ? "ACTIVE" : "INACTIVE"
                });
            }

            summaryLabel.setForeground(new Color(45, 55, 65));
            summaryLabel.setText(String.format("Saved presets: %d  |  Active: %d  |  Inactive: %d",
                    currentList.size(), activeCount, currentList.size() - activeCount));
        } catch (AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Access Denied", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 1146) {
                tableModel.setRowCount(0);
                summaryLabel.setForeground(new Color(165, 55, 25));
                summaryLabel.setText("Table 'saved_reports' not found. Import database/pharmacy_reports.sql in phpMyAdmin to enable presets.");
            } else {
                JOptionPane.showMessageDialog(this, "Database error loading saved presets: " + ex.getMessage(),
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void populateFormFromSelection() {
        int row = presetTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            return;
        }
        SavedReport r = currentList.get(row);
        selectedReportId = r.getReportId();
        selectedActive = r.isActive();

        codeField.setText(r.getReportCode());
        titleField.setText(r.getTitle());
        typeBox.setSelectedItem(r.getReportType());
        dateFromField.setText(r.getDateFrom() != null ? r.getDateFrom().toString() : "");
        dateToField.setText(r.getDateTo() != null ? r.getDateTo().toString() : "");
        filterSummaryField.setText(r.getFilterSummary() != null ? r.getFilterSummary() : "");
        notesField.setText(r.getNotes() != null ? r.getNotes() : "");
    }

    private void handleAdd() {
        try {
            LocalDate from = ReportCheck.checkOptionalDate(dateFromField.getText(), "Date From");
            LocalDate to = ReportCheck.checkOptionalDate(dateToField.getText(), "Date To");
            ReportType type = (ReportType) typeBox.getSelectedItem();

            reportManager.saveReportPreset(
                    codeField.getText(),
                    titleField.getText(),
                    type,
                    from,
                    to,
                    filterSummaryField.getText(),
                    notesField.getText()
            );

            JOptionPane.showMessageDialog(this, "Report preset saved successfully.",
                    "Saved", JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadPresets();
        } catch (InvalidInputException | DuplicateReportException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error saving preset: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleUpdate() {
        try {
            LocalDate from = ReportCheck.checkOptionalDate(dateFromField.getText(), "Date From");
            LocalDate to = ReportCheck.checkOptionalDate(dateToField.getText(), "Date To");
            ReportType type = (ReportType) typeBox.getSelectedItem();

            reportManager.updateReportPreset(
                    selectedReportId,
                    codeField.getText(),
                    titleField.getText(),
                    type,
                    from,
                    to,
                    filterSummaryField.getText(),
                    notesField.getText()
            );

            JOptionPane.showMessageDialog(this, "Report preset updated.",
                    "Updated", JOptionPane.INFORMATION_MESSAGE);
            loadPresets();
        } catch (InvalidInputException | DuplicateReportException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error updating preset: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleToggleActive() {
        try {
            boolean nextState = !selectedActive;
            reportManager.setReportPresetActive(selectedReportId, nextState);
            selectedActive = nextState;
            loadPresets();
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error updating status: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleDelete() {
        if (selectedReportId <= 0) {
            JOptionPane.showMessageDialog(this, "Select a saved report preset to delete.",
                    "Notice", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete saved report preset '" + codeField.getText() + "'?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            reportManager.deleteReportPreset(selectedReportId);
            clearForm();
            loadPresets();
        } catch (InvalidInputException | AccessDeniedException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Notice", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database error deleting preset: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void runSelectedPreset() {
        int row = presetTable.getSelectedRow();
        if (row < 0 || row >= currentList.size()) {
            JOptionPane.showMessageDialog(this, "Please select a saved report preset from the table first.",
                    "Notice", JOptionPane.WARNING_MESSAGE);
            return;
        }
        SavedReport preset = currentList.get(row);
        if (!preset.isActive()) {
            JOptionPane.showMessageDialog(this, "This preset is INACTIVE. Activate it first before running.",
                    "Inactive Preset", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            reportManager.markPresetRun(preset.getReportId());
        } catch (AccessDeniedException | SQLException ignored) {
        }
        if (runHandler != null) {
            runHandler.onRunPreset(preset);
        }
    }

    private void clearForm() {
        selectedReportId = -1;
        selectedActive = true;
        codeField.setText("");
        titleField.setText("");
        typeBox.setSelectedIndex(0);
        dateFromField.setText("");
        dateToField.setText("");
        filterSummaryField.setText("");
        notesField.setText("");
        presetTable.clearSelection();
    }
}
