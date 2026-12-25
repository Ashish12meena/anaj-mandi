package com.mandi.domain.policy;

import static com.mandi.domain.enums.Permission.*;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.mandi.domain.enums.Permission;

/**
 * The roles every firm starts with (docs/permissions-plan.md "Starter roles"). The owner can then
 * change, rename, add and delete roles. A role is a preset: choosing it copies its ticks onto a
 * staff member.
 *
 * <p>{@link #STAFF} is exactly what staff could do before permissions existed (PRD v2 4.6), so
 * existing staff keep their access: everything except settings, opening balances, the lock date,
 * the audit log, approving deductions, every cancel, stock adjustment, adding a cash or bank
 * account, owner money, and changing other people's drafts.
 */
public final class StarterRoles {

    /** A starter role: its {@code starter_key}, the English name stored, and its ticks. */
    public record Role(String key, String nameEn, Set<Permission> permissions) {
        public Role {
            if (!Permission.missingRequirements(permissions).isEmpty()) {
                throw new IllegalStateException("Starter role " + key + " breaks the see-first rule: "
                        + Permission.missingRequirements(permissions));
            }
            permissions = Collections.unmodifiableSet(EnumSet.copyOf(permissions));
        }
    }

    public static final Role STAFF = new Role("staff", "Staff", EnumSet.of(
            FARMER_VIEW, FARMER_EDIT, FARMER_DEACTIVATE, FARMER_STATEMENT,
            CLIENT_VIEW, CLIENT_EDIT, CLIENT_DEACTIVATE, CLIENT_STATEMENT,
            PURCHASE_VIEW, PURCHASE_DRAFT, PURCHASE_CONFIRM, PURCHASE_OVERRIDE_CHARGE, PURCHASE_PRINT,
            PURCHASE_CALCULATOR,
            STOCK_RECEIPT_RECEIVE,
            SALE_VIEW, SALE_DRAFT, SALE_CONFIRM, SALE_OVERRIDE_CHARGE, SALE_PRINT,
            FARMER_PAYMENT_VIEW, FARMER_PAYMENT_RECORD,
            CLIENT_RECEIPT_VIEW, CLIENT_RECEIPT_RECORD,
            DEDUCTION_VIEW, DEDUCTION_REQUEST,
            EXPENSE_VIEW, EXPENSE_RECORD, EXPENSE_PAY,
            MONEY_VIEW, MONEY_TRANSFER,
            STOCK_VIEW, STOCK_TRANSFER,
            REPORT_PURCHASE_REGISTER, REPORT_SALES_REGISTER, REPORT_STOCK, REPORT_PARTY_LEDGER, REPORT_PROFIT,
            REPORT_FINANCIAL_OVERVIEW, REPORT_DASHBOARD_MONEY, REPORT_EXPORT));

    public static final Role BUYING_AGENT = new Role("buying_agent", "Buying agent", EnumSet.of(
            FARMER_VIEW, FARMER_EDIT,
            PURCHASE_VIEW, PURCHASE_DRAFT, PURCHASE_CONFIRM, PURCHASE_PRINT, PURCHASE_CALCULATOR,
            STOCK_RECEIPT_RECEIVE));

    // Farmers and clients (see, statement): payments are made to them and checked against their statements.
    public static final Role ACCOUNTANT = new Role("accountant", "Accountant", EnumSet.of(
            FARMER_VIEW, FARMER_STATEMENT, CLIENT_VIEW, CLIENT_STATEMENT,
            FARMER_PAYMENT_VIEW, FARMER_PAYMENT_RECORD,
            CLIENT_RECEIPT_VIEW, CLIENT_RECEIPT_RECORD,
            EXPENSE_VIEW, EXPENSE_RECORD, EXPENSE_PAY,
            MONEY_VIEW, MONEY_ADD_ACCOUNT, MONEY_TRANSFER,
            REPORT_PURCHASE_REGISTER, REPORT_SALES_REGISTER, REPORT_STOCK, REPORT_PARTY_LEDGER, REPORT_PROFIT,
            REPORT_FINANCIAL_OVERVIEW, REPORT_DASHBOARD_MONEY, REPORT_EXPORT));

    // Seeing purchases comes with receiving stock on them.
    public static final Role GODOWN_KEEPER = new Role("godown_keeper", "Godown keeper", EnumSet.of(
            PURCHASE_VIEW, STOCK_RECEIPT_RECEIVE,
            STOCK_VIEW, STOCK_TRANSFER,
            REPORT_STOCK));

    /** In the order the Roles screen lists them. */
    public static final List<Role> ALL = List.of(STAFF, BUYING_AGENT, ACCOUNTANT, GODOWN_KEEPER);

    private StarterRoles() {
    }
}
