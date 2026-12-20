package pharmacy.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Represents a saved report preset stored in the saved_reports table (Member 6).
public class SavedReport {

    private int reportId;
    private String reportCode;
    private String title;
    private ReportType reportType;
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private String filterSummary;
    private String notes;
    private String createdBy;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime lastRunAt;

    // Constructor 1: creating a new report preset
    public SavedReport(String reportCode, String title, ReportType reportType,
                       LocalDate dateFrom, LocalDate dateTo, String filterSummary,
                       String notes, String createdBy) {
        this(0, reportCode, title, reportType, dateFrom, dateTo, filterSummary,
                notes, createdBy, true, LocalDateTime.now(), null);
    }

    // Constructor 2 (overloaded): loading a saved preset from the database
    public SavedReport(int reportId, String reportCode, String title, ReportType reportType,
                       LocalDate dateFrom, LocalDate dateTo, String filterSummary,
                       String notes, String createdBy, boolean active,
                       LocalDateTime createdAt, LocalDateTime lastRunAt) {
        this.reportId = reportId;
        this.reportCode = reportCode;
        this.title = title;
        this.reportType = reportType;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.filterSummary = filterSummary;
        this.notes = notes;
        this.createdBy = createdBy;
        this.active = active;
        this.createdAt = createdAt;
        this.lastRunAt = lastRunAt;
    }

    public String getDateRangeDisplay() {
        if (dateFrom == null && dateTo == null) {
            return "Live / All";
        }
        String from = dateFrom != null ? dateFrom.toString() : "...";
        String to = dateTo != null ? dateTo.toString() : "...";
        return from + " to " + to;
    }

    public int getReportId() {
        return reportId;
    }

    public void setReportId(int reportId) {
        this.reportId = reportId;
    }

    public String getReportCode() {
        return reportCode;
    }

    public void setReportCode(String reportCode) {
        this.reportCode = reportCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public ReportType getReportType() {
        return reportType;
    }

    public void setReportType(ReportType reportType) {
        this.reportType = reportType;
    }

    public LocalDate getDateFrom() {
        return dateFrom;
    }

    public void setDateFrom(LocalDate dateFrom) {
        this.dateFrom = dateFrom;
    }

    public LocalDate getDateTo() {
        return dateTo;
    }

    public void setDateTo(LocalDate dateTo) {
        this.dateTo = dateTo;
    }

    public String getFilterSummary() {
        return filterSummary;
    }

    public void setFilterSummary(String filterSummary) {
        this.filterSummary = filterSummary;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getLastRunAt() {
        return lastRunAt;
    }

    public void setLastRunAt(LocalDateTime lastRunAt) {
        this.lastRunAt = lastRunAt;
    }
}
