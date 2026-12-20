package pharmacy.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

// Holds cross-module statistics and chart datasets for the Executive Dashboard (Member 6).
public class DashboardStats {

    private LocalDate startDate;
    private LocalDate endDate;

    // Sales metrics
    private double periodSalesRevenue;
    private double periodCollectedAmount;
    private double outstandingReceivables;
    private int periodInvoiceCount;
    private int partialInvoiceCount;

    // Inventory metrics
    private int activeMedicinesCount;
    private int totalSaleableUnits;
    private double stockRetailValue;
    private int lowStockCount;
    private int outOfStockCount;
    private int nearExpiryBatchCount;
    private int expiredBatchCount;

    // Purchasing metrics
    private int activeSuppliersCount;
    private int openPurchaseOrders;
    private int overduePurchaseOrders;
    private double periodPurchaseSpend;

    // Customers, prescriptions & staff
    private int activeCustomersCount;
    private int pendingPrescriptionsCount;
    private int dispensedPrescriptionsCount;
    private int activeUsersCount;

    private HashMap<String, Integer> staffByRole = new HashMap<>();
    private LinkedHashMap<String, Double> revenueByDay = new LinkedHashMap<>();
    private LinkedHashMap<String, Double> stockValueByCategory = new LinkedHashMap<>();
    private ArrayList<String[]> attentionItems = new ArrayList<>();

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public double getPeriodSalesRevenue() {
        return periodSalesRevenue;
    }

    public void setPeriodSalesRevenue(double periodSalesRevenue) {
        this.periodSalesRevenue = periodSalesRevenue;
    }

    public double getPeriodCollectedAmount() {
        return periodCollectedAmount;
    }

    public void setPeriodCollectedAmount(double periodCollectedAmount) {
        this.periodCollectedAmount = periodCollectedAmount;
    }

    public double getOutstandingReceivables() {
        return outstandingReceivables;
    }

    public void setOutstandingReceivables(double outstandingReceivables) {
        this.outstandingReceivables = outstandingReceivables;
    }

    public int getPeriodInvoiceCount() {
        return periodInvoiceCount;
    }

    public void setPeriodInvoiceCount(int periodInvoiceCount) {
        this.periodInvoiceCount = periodInvoiceCount;
    }

    public int getPartialInvoiceCount() {
        return partialInvoiceCount;
    }

    public void setPartialInvoiceCount(int partialInvoiceCount) {
        this.partialInvoiceCount = partialInvoiceCount;
    }

    public int getActiveMedicinesCount() {
        return activeMedicinesCount;
    }

    public void setActiveMedicinesCount(int activeMedicinesCount) {
        this.activeMedicinesCount = activeMedicinesCount;
    }

    public int getTotalSaleableUnits() {
        return totalSaleableUnits;
    }

    public void setTotalSaleableUnits(int totalSaleableUnits) {
        this.totalSaleableUnits = totalSaleableUnits;
    }

    public double getStockRetailValue() {
        return stockRetailValue;
    }

    public void setStockRetailValue(double stockRetailValue) {
        this.stockRetailValue = stockRetailValue;
    }

    public int getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(int lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public int getOutOfStockCount() {
        return outOfStockCount;
    }

    public void setOutOfStockCount(int outOfStockCount) {
        this.outOfStockCount = outOfStockCount;
    }

    public int getNearExpiryBatchCount() {
        return nearExpiryBatchCount;
    }

    public void setNearExpiryBatchCount(int nearExpiryBatchCount) {
        this.nearExpiryBatchCount = nearExpiryBatchCount;
    }

    public int getExpiredBatchCount() {
        return expiredBatchCount;
    }

    public void setExpiredBatchCount(int expiredBatchCount) {
        this.expiredBatchCount = expiredBatchCount;
    }

    public int getActiveSuppliersCount() {
        return activeSuppliersCount;
    }

    public void setActiveSuppliersCount(int activeSuppliersCount) {
        this.activeSuppliersCount = activeSuppliersCount;
    }

    public int getOpenPurchaseOrders() {
        return openPurchaseOrders;
    }

    public void setOpenPurchaseOrders(int openPurchaseOrders) {
        this.openPurchaseOrders = openPurchaseOrders;
    }

    public int getOverduePurchaseOrders() {
        return overduePurchaseOrders;
    }

    public void setOverduePurchaseOrders(int overduePurchaseOrders) {
        this.overduePurchaseOrders = overduePurchaseOrders;
    }

    public double getPeriodPurchaseSpend() {
        return periodPurchaseSpend;
    }

    public void setPeriodPurchaseSpend(double periodPurchaseSpend) {
        this.periodPurchaseSpend = periodPurchaseSpend;
    }

    public int getActiveCustomersCount() {
        return activeCustomersCount;
    }

    public void setActiveCustomersCount(int activeCustomersCount) {
        this.activeCustomersCount = activeCustomersCount;
    }

    public int getPendingPrescriptionsCount() {
        return pendingPrescriptionsCount;
    }

    public void setPendingPrescriptionsCount(int pendingPrescriptionsCount) {
        this.pendingPrescriptionsCount = pendingPrescriptionsCount;
    }

    public int getDispensedPrescriptionsCount() {
        return dispensedPrescriptionsCount;
    }

    public void setDispensedPrescriptionsCount(int dispensedPrescriptionsCount) {
        this.dispensedPrescriptionsCount = dispensedPrescriptionsCount;
    }

    public int getActiveUsersCount() {
        return activeUsersCount;
    }

    public void setActiveUsersCount(int activeUsersCount) {
        this.activeUsersCount = activeUsersCount;
    }

    public HashMap<String, Integer> getStaffByRole() {
        return staffByRole;
    }

    public void setStaffByRole(HashMap<String, Integer> staffByRole) {
        this.staffByRole = staffByRole != null ? staffByRole : new HashMap<>();
    }

    public LinkedHashMap<String, Double> getRevenueByDay() {
        return revenueByDay;
    }

    public void setRevenueByDay(LinkedHashMap<String, Double> revenueByDay) {
        this.revenueByDay = revenueByDay != null ? revenueByDay : new LinkedHashMap<>();
    }

    public LinkedHashMap<String, Double> getStockValueByCategory() {
        return stockValueByCategory;
    }

    public void setStockValueByCategory(LinkedHashMap<String, Double> stockValueByCategory) {
        this.stockValueByCategory = stockValueByCategory != null ? stockValueByCategory : new LinkedHashMap<>();
    }

    public ArrayList<String[]> getAttentionItems() {
        return attentionItems;
    }

    public void setAttentionItems(ArrayList<String[]> attentionItems) {
        this.attentionItems = attentionItems != null ? attentionItems : new ArrayList<>();
    }
}
