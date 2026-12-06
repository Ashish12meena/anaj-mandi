package com.mandi.domain.policy;

import java.util.List;

import com.mandi.domain.enums.AccountType;
import com.mandi.domain.enums.ExpenseCategoryKey;

/**
 * What every new firm starts with (sql/v1 README section 4, PRD 4.2-4.3, 15.2, 17).
 *
 * <p>English names are stored as the fallback; screens and bills show accounts and seeded
 * categories in the user's language from the frontend translation file, by
 * {@code system_key}.
 */
public final class FirmStarterSet {

    /** A system ledger account. */
    public record Account(String code, String nameEn, AccountType type, String systemKey) {
    }

    /** A seeded expense category and the code of its own expense account. */
    public record Category(ExpenseCategoryKey key, String nameEn, String ledgerCode) {
    }

    public static final List<Account> SYSTEM_ACCOUNTS = List.of(
            new Account("1001", "Stock", AccountType.ASSET, "stock"),
            new Account("1002", "Stock in transit", AccountType.ASSET, "stock_in_transit"),
            new Account("1003", "Client receivable", AccountType.ASSET, "client_receivable"),
            new Account("2001", "Farmer payable", AccountType.LIABILITY, "farmer_payable"),
            new Account("2002", "Expenses payable", AccountType.LIABILITY, "expenses_payable"),
            new Account("3001", "Owner capital", AccountType.EQUITY, "owner_capital"),
            new Account("3002", "Owner drawings", AccountType.EQUITY, "owner_drawings"),
            new Account("3003", "Opening balance equity", AccountType.EQUITY, "opening_balance_equity"),
            new Account("4001", "Sales", AccountType.INCOME, "sales"),
            new Account("4002", "Farmer deductions recovered", AccountType.INCOME, "farmer_deductions_recovered"),
            new Account("4003", "Farmer adjustments recovered", AccountType.INCOME, "farmer_adjustments_recovered"),
            new Account("4004", "Stock adjustment gain", AccountType.INCOME, "stock_adjustment_gain"),
            new Account("5001", "Cost of goods sold", AccountType.EXPENSE, "cost_of_goods_sold"),
            new Account("5002", "Sale invoice deductions", AccountType.EXPENSE, "sale_invoice_deductions"),
            new Account("5003", "Stock adjustment loss", AccountType.EXPENSE, "stock_adjustment_loss"));

    public static final List<Category> EXPENSE_CATEGORIES = List.of(
            new Category(ExpenseCategoryKey.LABOUR, "Labour / Hamali", "5101"),
            new Category(ExpenseCategoryKey.TRANSPORT, "Transport / Freight", "5102"),
            new Category(ExpenseCategoryKey.LOADING, "Loading / Unloading", "5103"),
            new Category(ExpenseCategoryKey.MANDI_FEE, "Mandi fee paid", "5104"),
            new Category(ExpenseCategoryKey.WEIGHMENT, "Weighment", "5105"),
            new Category(ExpenseCategoryKey.BAGS, "Bags", "5106"),
            new Category(ExpenseCategoryKey.RENT, "Rent", "5107"),
            new Category(ExpenseCategoryKey.SALARY, "Salary", "5108"),
            new Category(ExpenseCategoryKey.ELECTRICITY, "Electricity", "5109"),
            new Category(ExpenseCategoryKey.MISC, "Miscellaneous", "5110"));

    public static final String CASH_ACCOUNT_NAME = "Cash";
    public static final String CASH_LEDGER_CODE = "1101";
    public static final String MAIN_GODOWN_NAME = "Main godown";

    private FirmStarterSet() {
    }
}
