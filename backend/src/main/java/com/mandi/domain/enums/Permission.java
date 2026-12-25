package com.mandi.domain.enums;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.AttributeConverter;

/**
 * What a staff member may do in a firm (docs/permissions-plan.md). The list is fixed here; firms
 * cannot invent new ones. Owners have every permission and none are stored for them. Managing
 * users, roles and permissions is not in the list: it is the owner's only, so nobody can give
 * themselves more access.
 *
 * <p>Stored in {@code firm_role_permissions} and {@code firm_membership_permissions} as the
 * {@link #key()} ({@code 'purchase.cancel'}), db/migration/V1_02__firm.sql. A permission with a
 * {@link #requires()} needs it too: "see" comes with the rest of its area.
 */
public enum Permission {

    // ---- Farmers
    FARMER_VIEW("farmer.view", Area.FARMERS, null),
    FARMER_EDIT("farmer.edit", Area.FARMERS, FARMER_VIEW),
    FARMER_DEACTIVATE("farmer.deactivate", Area.FARMERS, FARMER_VIEW),
    FARMER_STATEMENT("farmer.statement", Area.FARMERS, FARMER_VIEW),

    // ---- Clients
    CLIENT_VIEW("client.view", Area.CLIENTS, null),
    CLIENT_EDIT("client.edit", Area.CLIENTS, CLIENT_VIEW),
    CLIENT_DEACTIVATE("client.deactivate", Area.CLIENTS, CLIENT_VIEW),
    CLIENT_STATEMENT("client.statement", Area.CLIENTS, CLIENT_VIEW),

    // ---- Purchases
    PURCHASE_VIEW("purchase.view", Area.PURCHASES, null),
    PURCHASE_DRAFT("purchase.draft", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_CONFIRM("purchase.confirm", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_OVERRIDE_CHARGE("purchase.override_charge", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_EDIT_OTHERS_DRAFTS("purchase.edit_others_drafts", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_CANCEL("purchase.cancel", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_PRINT("purchase.print", Area.PURCHASES, PURCHASE_VIEW),
    PURCHASE_CALCULATOR("purchase.calculator", Area.PURCHASES, null),

    // ---- Stock receipts (received against a purchase)
    STOCK_RECEIPT_RECEIVE("stock_receipt.receive", Area.STOCK_RECEIPTS, PURCHASE_VIEW),
    STOCK_RECEIPT_CANCEL("stock_receipt.cancel", Area.STOCK_RECEIPTS, PURCHASE_VIEW),

    // ---- Sales
    SALE_VIEW("sale.view", Area.SALES, null),
    SALE_DRAFT("sale.draft", Area.SALES, SALE_VIEW),
    SALE_CONFIRM("sale.confirm", Area.SALES, SALE_VIEW),
    SALE_OVERRIDE_CHARGE("sale.override_charge", Area.SALES, SALE_VIEW),
    SALE_EDIT_OTHERS_DRAFTS("sale.edit_others_drafts", Area.SALES, SALE_VIEW),
    SALE_CANCEL("sale.cancel", Area.SALES, SALE_VIEW),
    SALE_PRINT("sale.print", Area.SALES, SALE_VIEW),

    // ---- Farmer payments
    FARMER_PAYMENT_VIEW("farmer_payment.view", Area.FARMER_PAYMENTS, null),
    FARMER_PAYMENT_RECORD("farmer_payment.record", Area.FARMER_PAYMENTS, FARMER_PAYMENT_VIEW),
    FARMER_PAYMENT_CANCEL("farmer_payment.cancel", Area.FARMER_PAYMENTS, FARMER_PAYMENT_VIEW),

    // ---- Client receipts
    CLIENT_RECEIPT_VIEW("client_receipt.view", Area.CLIENT_RECEIPTS, null),
    CLIENT_RECEIPT_RECORD("client_receipt.record", Area.CLIENT_RECEIPTS, CLIENT_RECEIPT_VIEW),
    CLIENT_RECEIPT_CANCEL("client_receipt.cancel", Area.CLIENT_RECEIPTS, CLIENT_RECEIPT_VIEW),

    // ---- Additional farmer deductions
    DEDUCTION_VIEW("deduction.view", Area.DEDUCTIONS, null),
    DEDUCTION_REQUEST("deduction.request", Area.DEDUCTIONS, DEDUCTION_VIEW),
    DEDUCTION_APPROVE("deduction.approve", Area.DEDUCTIONS, DEDUCTION_VIEW),
    DEDUCTION_CANCEL("deduction.cancel", Area.DEDUCTIONS, DEDUCTION_VIEW),

    // ---- Expenses
    EXPENSE_VIEW("expense.view", Area.EXPENSES, null),
    EXPENSE_RECORD("expense.record", Area.EXPENSES, EXPENSE_VIEW),
    EXPENSE_PAY("expense.pay", Area.EXPENSES, EXPENSE_VIEW),
    EXPENSE_CANCEL("expense.cancel", Area.EXPENSES, EXPENSE_VIEW),

    // ---- Cash and bank
    MONEY_VIEW("money.view", Area.CASH_BANK, null),
    MONEY_ADD_ACCOUNT("money.add_account", Area.CASH_BANK, MONEY_VIEW),
    MONEY_TRANSFER("money.transfer", Area.CASH_BANK, MONEY_VIEW),
    MONEY_CANCEL_TRANSFER("money.cancel_transfer", Area.CASH_BANK, MONEY_VIEW),
    MONEY_OWNER_MONEY("money.owner_money", Area.CASH_BANK, MONEY_VIEW),
    MONEY_CANCEL_OWNER_MONEY("money.cancel_owner_money", Area.CASH_BANK, MONEY_VIEW),

    // ---- Stock
    STOCK_VIEW("stock.view", Area.STOCK, null),
    STOCK_TRANSFER("stock.transfer", Area.STOCK, STOCK_VIEW),
    STOCK_CANCEL_TRANSFER("stock.cancel_transfer", Area.STOCK, STOCK_VIEW),
    STOCK_ADJUST("stock.adjust", Area.STOCK, STOCK_VIEW),
    STOCK_CANCEL_ADJUSTMENT("stock.cancel_adjustment", Area.STOCK, STOCK_VIEW),

    // ---- Reports
    REPORT_PURCHASE_REGISTER("report.purchase_register", Area.REPORTS, null),
    REPORT_SALES_REGISTER("report.sales_register", Area.REPORTS, null),
    REPORT_STOCK("report.stock", Area.REPORTS, null),
    REPORT_PARTY_LEDGER("report.party_ledger", Area.REPORTS, null),
    REPORT_PROFIT("report.profit", Area.REPORTS, null),
    REPORT_FINANCIAL_OVERVIEW("report.financial_overview", Area.REPORTS, null),
    REPORT_DASHBOARD_MONEY("report.dashboard_money", Area.REPORTS, null),
    REPORT_EXPORT("report.export", Area.REPORTS, null),

    // ---- Settings (reading them stays open to every member: the entry screens need them)
    SETTINGS_FIRM("settings.firm", Area.SETTINGS, null),
    SETTINGS_MANDIS("settings.mandis", Area.SETTINGS, null),
    SETTINGS_CROPS("settings.crops", Area.SETTINGS, null),
    SETTINGS_GODOWNS("settings.godowns", Area.SETTINGS, null),
    SETTINGS_OPENING_BALANCES("settings.opening_balances", Area.SETTINGS, null),
    SETTINGS_LOCK("settings.lock", Area.SETTINGS, null),
    SETTINGS_AUDIT_LOG("settings.audit_log", Area.SETTINGS, null);

    /** The groups the Permissions screen shows, in this order. */
    public enum Area {
        FARMERS, CLIENTS, PURCHASES, STOCK_RECEIPTS, SALES, FARMER_PAYMENTS, CLIENT_RECEIPTS, DEDUCTIONS,
        EXPENSES, CASH_BANK, STOCK, REPORTS, SETTINGS
    }

    private static final Map<String, Permission> BY_KEY = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(Permission::key, Function.identity()));

    private final String key;
    private final Area area;
    private final Permission requires;

    Permission(String key, Area area, Permission requires) {
        this.key = key;
        this.area = area;
        this.requires = requires;
    }

    /** The stored and API form, e.g. {@code purchase.cancel}. */
    public String key() {
        return key;
    }

    public Area area() {
        return area;
    }

    /** The permission this one needs ("see" of its area), or null. */
    public Permission requires() {
        return requires;
    }

    public static Optional<Permission> fromKey(String key) {
        return Optional.ofNullable(key == null ? null : BY_KEY.get(key));
    }

    /** The permissions of {@code ticks} whose {@link #requires()} is missing from it; empty when the set is valid. */
    public static Set<Permission> missingRequirements(Collection<Permission> ticks) {
        Set<Permission> set = ticks.isEmpty() ? EnumSet.noneOf(Permission.class) : EnumSet.copyOf(ticks);
        Set<Permission> broken = EnumSet.noneOf(Permission.class);
        for (Permission p : set) {
            if (p.requires != null && !set.contains(p.requires)) {
                broken.add(p);
            }
        }
        return broken;
    }

    /** Stores a permission as its {@link #key()}. Use with {@code @Convert(converter = Permission.JpaConverter.class)}. */
    public static class JpaConverter implements AttributeConverter<Permission, String> {

        @Override
        public String convertToDatabaseColumn(Permission value) {
            return value == null ? null : value.key;
        }

        @Override
        public Permission convertToEntityAttribute(String value) {
            return value == null ? null : fromKey(value)
                    .orElseThrow(() -> new IllegalStateException("Unknown permission key in the database: " + value));
        }
    }
}
