package pharmacy.reports;

import pharmacy.error.AccessDeniedException;
import pharmacy.error.DuplicateReportException;
import pharmacy.error.InvalidInputException;
import pharmacy.error.ReportGenerationException;
import pharmacy.model.DashboardStats;
import pharmacy.model.InventoryReport;
import pharmacy.model.PharmacyReport;
import pharmacy.model.PurchaseReport;
import pharmacy.model.ReportType;
import pharmacy.model.SalesReport;
import pharmacy.model.SavedReport;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;

// Interface defining reporting, dashboard analytics, export, and preset operations (Abstraction).
public interface ReportOperations {

    DashboardStats loadDashboardStats(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException;

    // Overloaded sales report methods (Polymorphism)
    SalesReport generateSalesReport(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException;

    SalesReport generateSalesReport(LocalDate startDate, LocalDate endDate, String statusFilter,
                                    String paymentMethodFilter, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException;

    // Overloaded inventory report methods (Polymorphism)
    InventoryReport generateInventoryReport()
            throws AccessDeniedException, InvalidInputException, SQLException;

    InventoryReport generateInventoryReport(String categoryFilter, String healthFilter,
                                            int expiryWindowDays, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException;

    // Overloaded purchase report methods (Polymorphism)
    PurchaseReport generatePurchaseReport(LocalDate startDate, LocalDate endDate)
            throws AccessDeniedException, InvalidInputException, SQLException;

    PurchaseReport generatePurchaseReport(LocalDate startDate, LocalDate endDate, String statusFilter,
                                          int supplierId, String keyword)
            throws AccessDeniedException, InvalidInputException, SQLException;

    // File exports
    File exportReportToText(PharmacyReport report)
            throws AccessDeniedException, ReportGenerationException, IOException;

    File exportReportToCsv(PharmacyReport report)
            throws AccessDeniedException, ReportGenerationException, IOException;

    // Saved report presets CRUD + overloaded search
    SavedReport saveReportPreset(String code, String title, ReportType type, LocalDate dateFrom,
                                 LocalDate dateTo, String filterSummary, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateReportException, SQLException;

    void updateReportPreset(int reportId, String code, String title, ReportType type, LocalDate dateFrom,
                            LocalDate dateTo, String filterSummary, String notes)
            throws AccessDeniedException, InvalidInputException, DuplicateReportException, SQLException;

    void setReportPresetActive(int reportId, boolean active)
            throws AccessDeniedException, InvalidInputException, SQLException;

    void deleteReportPreset(int reportId)
            throws AccessDeniedException, InvalidInputException, SQLException;

    void markPresetRun(int reportId) throws AccessDeniedException, SQLException;

    ArrayList<SavedReport> findSavedReports(String keyword) throws AccessDeniedException, SQLException;

    ArrayList<SavedReport> findSavedReports(String keyword, String typeFilter, String statusFilter)
            throws AccessDeniedException, SQLException;
}
