package com.mandi.common.error;

/**
 * Every failure a caller can observe (docs/architecture.md section 6.7).
 *
 * <p>General cases use the shared wire codes below. Resource failures are added as
 * {@code <RESOURCE>_<PROBLEM>} when the feature is built, e.g. {@code PURCHASE_NOT_FOUND},
 * {@code PURCHASE_LOCKED_PERIOD}. Never rename a constant: the frontend translates by code.
 */
public enum MandiErrorCode implements ErrorCode {

    // ---- shared wire codes -------------------------------------------------
    BAD_REQUEST("BAD_REQUEST", 400, ErrorCategory.CLIENT, "The request could not be read."),
    UNAUTHORIZED("UNAUTHORIZED", 401, ErrorCategory.CLIENT, "Please log in."),
    FORBIDDEN("FORBIDDEN", 403, ErrorCategory.CLIENT, "You do not have permission for this action."),
    NOT_FOUND("NOT_FOUND", 404, ErrorCategory.CLIENT, "Not found."),
    METHOD_NOT_ALLOWED("METHOD_NOT_ALLOWED", 405, ErrorCategory.CLIENT, "This action is not supported here."),
    CONFLICT("CONFLICT", 409, ErrorCategory.BUSINESS, "The record was changed by someone else. Please reload."),
    VALIDATION_FAILED("VALIDATION_FAILED", 422, ErrorCategory.CLIENT, "Some fields are not valid."),
    DEPENDENCY_FAILURE("DEPENDENCY_FAILURE", 502, ErrorCategory.EXTERNAL_SERVICE, "A connected service is not responding. Please try again."),
    TIMEOUT("TIMEOUT", 504, ErrorCategory.EXTERNAL_SERVICE, "The request took too long. Please try again."),
    INTERNAL_ERROR("INTERNAL_ERROR", 500, ErrorCategory.SYSTEM, "Something went wrong. Please try again."),
    CSRF_TOKEN_INVALID("CSRF_TOKEN_INVALID", 403, ErrorCategory.CLIENT, "Your page is out of date. Please reload and try again."),

    // ---- identity: registration, login, OTP, password (PRD 4.1) --------------
    MOBILE_ALREADY_REGISTERED("MOBILE_ALREADY_REGISTERED", 409, ErrorCategory.BUSINESS, "An account with this mobile number already exists. Please log in."),
    INVALID_CREDENTIALS("INVALID_CREDENTIALS", 401, ErrorCategory.CLIENT, "Mobile number or password is wrong."),
    LOGIN_BLOCKED("LOGIN_BLOCKED", 429, ErrorCategory.CLIENT, "Too many wrong attempts. Please try again after 15 minutes or reset your password."),
    MOBILE_NOT_VERIFIED("MOBILE_NOT_VERIFIED", 403, ErrorCategory.BUSINESS, "This mobile number is not verified yet. Please finish creating your account."),
    ACCOUNT_DEACTIVATED("ACCOUNT_DEACTIVATED", 403, ErrorCategory.BUSINESS, "This account is deactivated."),
    NOT_PLATFORM_ADMIN("NOT_PLATFORM_ADMIN", 403, ErrorCategory.BUSINESS,
            "This account cannot open the admin area. Firm users log in on the normal log in page."),
    USER_NOT_FOUND("USER_NOT_FOUND", 404, ErrorCategory.CLIENT, "No account uses this mobile number."),
    OTP_INVALID("OTP_INVALID", 422, ErrorCategory.CLIENT, "The code is wrong. Please check the SMS and try again."),
    OTP_EXPIRED("OTP_EXPIRED", 422, ErrorCategory.CLIENT, "The code has expired. Please ask for a new code."),
    OTP_TOO_MANY_ATTEMPTS("OTP_TOO_MANY_ATTEMPTS", 429, ErrorCategory.CLIENT, "Too many wrong codes. Please ask for a new code."),
    OTP_RESEND_TOO_SOON("OTP_RESEND_TOO_SOON", 429, ErrorCategory.CLIENT, "Please wait a few seconds before asking for another code."),
    OTP_LIMIT_REACHED("OTP_LIMIT_REACHED", 429, ErrorCategory.CLIENT, "Too many codes sent to this number. Please try again in an hour."),
    PASSWORD_RESET_NOT_VERIFIED("PASSWORD_RESET_NOT_VERIFIED", 403, ErrorCategory.CLIENT, "Please verify the code sent to your mobile again."),
    FIRST_LOGIN_REQUIRED("FIRST_LOGIN_REQUIRED", 403, ErrorCategory.BUSINESS,
            "A firm has added this mobile number. Verify it with a code and set your password first."),
    NO_INVITE("NO_INVITE", 404, ErrorCategory.CLIENT,
            "No firm has added this mobile number. Ask the firm owner, or create an account."),
    WRONG_PASSWORD("WRONG_PASSWORD", 422, ErrorCategory.CLIENT, "Your current password is wrong."),
    MOBILE_IN_USE("MOBILE_IN_USE", 409, ErrorCategory.BUSINESS, "Another account already uses this mobile number."),
    SAME_MOBILE("SAME_MOBILE", 422, ErrorCategory.CLIENT, "This is already your mobile number."),

    // ---- firm and mandis (PRD 4.2-4.5, 5.1) -----------------------------------
    MANDI_NOT_FOUND("MANDI_NOT_FOUND", 404, ErrorCategory.CLIENT, "This mandi is not available."),
    NO_DEFAULT_MANDI("NO_DEFAULT_MANDI", 409, ErrorCategory.BUSINESS, "No default mandi is set up yet. Please choose a mandi."),
    MANDI_NAME_TAKEN("MANDI_NAME_TAKEN", 409, ErrorCategory.BUSINESS, "A mandi with this name, district and state already exists."),
    MANDI_IS_APP_DEFAULT("MANDI_IS_APP_DEFAULT", 409, ErrorCategory.BUSINESS,
            "This is the app default mandi. Choose another default before deactivating it."),
    MANDI_INACTIVE("MANDI_INACTIVE", 409, ErrorCategory.BUSINESS, "This mandi is inactive. Activate it first."),
    MANDI_NOT_SET_UP("MANDI_NOT_SET_UP", 409, ErrorCategory.BUSINESS,
            "This mandi has no standard charges yet. Add its charges before making it the default."),
    FIRM_NOT_FOUND("FIRM_NOT_FOUND", 404, ErrorCategory.CLIENT, "Firm not found."),
    NO_ACTIVE_FIRM("NO_ACTIVE_FIRM", 409, ErrorCategory.CLIENT, "Open or create a firm first."),
    OWNER_ONLY("OWNER_ONLY", 403, ErrorCategory.CLIENT, "Only an owner of this firm can do this."),
    PERMISSION_REQUIRED("PERMISSION_REQUIRED", 403, ErrorCategory.CLIENT, "You do not have permission for this."),
    GODOWN_NOT_FOUND("GODOWN_NOT_FOUND", 404, ErrorCategory.CLIENT, "Godown not found."),
    GODOWN_NAME_TAKEN("GODOWN_NAME_TAKEN", 409, ErrorCategory.BUSINESS, "This firm already has a godown with this name."),
    GODOWN_IS_DEFAULT("GODOWN_IS_DEFAULT", 409, ErrorCategory.BUSINESS, "This is the default godown. Make another godown the default first."),
    GODOWN_HAS_STOCK("GODOWN_HAS_STOCK", 409, ErrorCategory.BUSINESS, "This godown still holds stock. Move or sell it first."),
    GODOWN_INACTIVE("GODOWN_INACTIVE", 409, ErrorCategory.BUSINESS, "This godown is deactivated. Reactivate it first."),
    CROP_NOT_FOUND("CROP_NOT_FOUND", 404, ErrorCategory.CLIENT, "Crop not found."),
    CROP_NAME_TAKEN("CROP_NAME_TAKEN", 409, ErrorCategory.BUSINESS, "A crop with this name already exists."),
    CROP_IS_SYSTEM("CROP_IS_SYSTEM", 409, ErrorCategory.BUSINESS, "System crops are managed by the platform. You can set your bag weight for them."),
    CROP_HAS_STOCK("CROP_HAS_STOCK", 409, ErrorCategory.BUSINESS, "This crop is still in stock. Sell or adjust it first."),
    STOCK_RECEIPT_MODE_IN_USE("STOCK_RECEIPT_MODE_IN_USE", 409, ErrorCategory.BUSINESS,
            "Some purchases are still waiting for their stock to be received. Receive them before changing this setting."),

    // ---- mandi settings: charges, weight, rounding, bag weights (PRD 5.3-5.8) -----
    MANDI_ALREADY_ADDED("MANDI_ALREADY_ADDED", 409, ErrorCategory.BUSINESS, "This mandi is already added to the firm."),
    RULE_NOT_FOUND("RULE_NOT_FOUND", 404, ErrorCategory.CLIENT, "Rule not found."),
    RULE_ENDED("RULE_ENDED", 409, ErrorCategory.BUSINESS, "This rule has already ended. Change the rule that follows it instead."),
    RULE_DATE_LOCKED("RULE_DATE_LOCKED", 409, ErrorCategory.BUSINESS,
            "The books are locked up to this date. Choose a date after the lock date."),
    RULE_DATE_BEFORE_START("RULE_DATE_BEFORE_START", 409, ErrorCategory.BUSINESS,
            "This date is before the current rule starts. Choose its start date or a later date."),
    RULE_OVERLAP("RULE_OVERLAP", 409, ErrorCategory.BUSINESS,
            "Another rule already covers these dates. Change that rule instead."),
    EXPENSE_CATEGORY_NOT_FOUND("EXPENSE_CATEGORY_NOT_FOUND", 404, ErrorCategory.CLIENT, "Expense category not found."),
    NO_STANDARD_UPDATE("NO_STANDARD_UPDATE", 409, ErrorCategory.BUSINESS, "There is no new standard update for this mandi."),
    STANDARD_RULE_TAKEN("STANDARD_RULE_TAKEN", 409, ErrorCategory.BUSINESS,
            "This mandi already has a standard rule for that. Change that rule instead."),
    NOTHING_TO_PUBLISH("NOTHING_TO_PUBLISH", 409, ErrorCategory.BUSINESS, "There are no changes to publish since the last time."),

    // ---- firm users (PRD 4.1 "Adding staff", 4.6) ------------------------------
    MEMBER_NOT_FOUND("MEMBER_NOT_FOUND", 404, ErrorCategory.CLIENT, "This person is not a member of the firm."),
    MEMBER_ALREADY_ADDED("MEMBER_ALREADY_ADDED", 409, ErrorCategory.BUSINESS,
            "This person is already in the firm. If their access is deactivated, reactivate it."),
    MEMBER_IS_YOU("MEMBER_IS_YOU", 409, ErrorCategory.BUSINESS, "You cannot change your own access. Ask another owner."),
    MEMBER_IS_OWNER("MEMBER_IS_OWNER", 409, ErrorCategory.BUSINESS, "An owner can do everything and has no permissions to change."),
    ROLE_NOT_FOUND("ROLE_NOT_FOUND", 404, ErrorCategory.CLIENT, "This role is not in the firm any more."),
    ROLE_NAME_TAKEN("ROLE_NAME_TAKEN", 409, ErrorCategory.BUSINESS, "The firm already has a role with this name."),
    LAST_OWNER("LAST_OWNER", 409, ErrorCategory.BUSINESS, "A firm needs at least one active owner."),

    // ---- farmers and clients (PRD 7) ----------------------------------------
    PARTY_NOT_FOUND("PARTY_NOT_FOUND", 404, ErrorCategory.CLIENT, "Not found. It may belong to another firm."),
    PARTY_HAS_BALANCE("PARTY_HAS_BALANCE", 409, ErrorCategory.BUSINESS,
            "This record still has a balance. Settle it before deactivating."),

    // ---- lock date and financial year (PRD 20.4) ------------------------------
    DATE_LOCKED("DATE_LOCKED", 409, ErrorCategory.BUSINESS,
            "The books are locked up to the lock date. Use a later date, or an owner can unlock the books."),
    LOCK_DATE_IN_FUTURE("LOCK_DATE_IN_FUTURE", 422, ErrorCategory.CLIENT, "The lock date cannot be later than today."),
    YEAR_NOT_ENDED("YEAR_NOT_ENDED", 409, ErrorCategory.BUSINESS,
            "This financial year has not ended yet. It can be closed from 1 April."),
    YEAR_ALREADY_CLOSED("YEAR_ALREADY_CLOSED", 409, ErrorCategory.BUSINESS, "This financial year is already closed."),

    // ---- cash/bank accounts and opening balances (PRD 13.2, 16) ------------------
    MONEY_ACCOUNT_NOT_FOUND("MONEY_ACCOUNT_NOT_FOUND", 404, ErrorCategory.CLIENT, "Cash or bank account not found."),
    MONEY_ACCOUNT_NAME_TAKEN("MONEY_ACCOUNT_NAME_TAKEN", 409, ErrorCategory.BUSINESS,
            "This firm already has a cash or bank account with this name."),
    OPENING_NOT_FOUND("OPENING_NOT_FOUND", 404, ErrorCategory.CLIENT, "Opening balance not found."),
    OPENING_ALREADY_ENTERED("OPENING_ALREADY_ENTERED", 409, ErrorCategory.BUSINESS,
            "An opening balance is already entered for this. Cancel it first to enter it again."),
    OPENING_ALREADY_CANCELLED("OPENING_ALREADY_CANCELLED", 409, ErrorCategory.BUSINESS,
            "This opening balance is already cancelled."),
    STOCK_NOT_ENOUGH("STOCK_NOT_ENOUGH", 409, ErrorCategory.BUSINESS,
            "Not enough stock in this godown. Some of it has already been sold or moved."),

    // ---- purchases (PRD 9, 10, 20) --------------------------------------------
    PURCHASE_NOT_FOUND("PURCHASE_NOT_FOUND", 404, ErrorCategory.CLIENT, "Purchase not found. It may belong to another firm."),
    PURCHASE_NOT_DRAFT("PURCHASE_NOT_DRAFT", 409, ErrorCategory.BUSINESS,
            "This purchase is no longer a draft. It may have just been confirmed."),
    PURCHASE_NOT_CONFIRMED("PURCHASE_NOT_CONFIRMED", 409, ErrorCategory.BUSINESS, "Only a confirmed purchase can do this."),
    DRAFT_NOT_YOURS("DRAFT_NOT_YOURS", 403, ErrorCategory.CLIENT,
            "Only the person who made this draft, or an owner, can change it."),
    PURCHASE_TOTAL_CHANGED("PURCHASE_TOTAL_CHANGED", 409, ErrorCategory.BUSINESS,
            "The net payable has changed (the mandi charges may have changed). Check the calculation and confirm again."),
    PURCHASE_NET_PAYABLE_NEGATIVE("PURCHASE_NET_PAYABLE_NEGATIVE", 409, ErrorCategory.BUSINESS,
            "The deductions are more than the purchase amount. Check the charges."),
    PARTY_INACTIVE("PARTY_INACTIVE", 409, ErrorCategory.BUSINESS, "This farmer or client is deactivated. Reactivate them first."),

    // ---- sales (PRD 14, 20) ------------------------------------------------------
    SALE_NOT_FOUND("SALE_NOT_FOUND", 404, ErrorCategory.CLIENT, "Sale not found. It may belong to another firm."),
    SALE_NOT_DRAFT("SALE_NOT_DRAFT", 409, ErrorCategory.BUSINESS,
            "This sale is no longer a draft. It may have just been confirmed."),
    SALE_NOT_CONFIRMED("SALE_NOT_CONFIRMED", 409, ErrorCategory.BUSINESS, "Only a confirmed sale can do this."),
    SALE_TOTAL_CHANGED("SALE_TOTAL_CHANGED", 409, ErrorCategory.BUSINESS,
            "The net receivable has changed (the sale charges may have changed). Check the calculation and confirm again."),
    SALE_NET_RECEIVABLE_NEGATIVE("SALE_NET_RECEIVABLE_NEGATIVE", 409, ErrorCategory.BUSINESS,
            "The deductions are more than the sale amount. Check the charges."),

    // ---- double taps and retries (architecture.md 6.5) -----------------------------
    IDEMPOTENCY_KEY_REQUIRED("IDEMPOTENCY_KEY_REQUIRED", 400, ErrorCategory.CLIENT,
            "This action needs an X-Idempotency-Key header (8 to 128 letters, digits, '.', '_', ':' or '-')."),
    IDEMPOTENCY_KEY_REUSED("IDEMPOTENCY_KEY_REUSED", 409, ErrorCategory.CLIENT,
            "This idempotency key was already used for a different request."),
    IDEMPOTENCY_KEY_IN_PROGRESS("IDEMPOTENCY_KEY_IN_PROGRESS", 409, ErrorCategory.BUSINESS,
            "This action is still being saved. Wait a moment and check before trying again."),

    // ---- stock receipts (PRD 11.2) ------------------------------------------------
    STOCK_RECEIPT_NOT_FOUND("STOCK_RECEIPT_NOT_FOUND", 404, ErrorCategory.CLIENT, "Stock receipt not found."),
    STOCK_RECEIPT_CANCELLED("STOCK_RECEIPT_CANCELLED", 409, ErrorCategory.BUSINESS, "This stock receipt is already cancelled."),
    RECEIPT_MORE_THAN_PENDING("RECEIPT_MORE_THAN_PENDING", 409, ErrorCategory.BUSINESS,
            "This is more than is still to be received for this purchase."),
    STOCK_TRANSFER_NOT_FOUND("STOCK_TRANSFER_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Stock transfer not found. It may belong to another firm."),
    STOCK_TRANSFER_CANCELLED("STOCK_TRANSFER_CANCELLED", 409, ErrorCategory.BUSINESS, "This stock transfer is already cancelled."),
    STOCK_ADJUSTMENT_NOT_FOUND("STOCK_ADJUSTMENT_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Stock adjustment not found. It may belong to another firm."),
    STOCK_ADJUSTMENT_CANCELLED("STOCK_ADJUSTMENT_CANCELLED", 409, ErrorCategory.BUSINESS,
            "This stock adjustment is already cancelled."),
    EXPORT_TOO_LARGE("EXPORT_TOO_LARGE", 409, ErrorCategory.BUSINESS,
            "More than 10,000 rows match. Choose shorter dates or more filters and export again."),
    BAG_CORRECTION_NO_STOCK("BAG_CORRECTION_NO_STOCK", 409, ErrorCategory.BUSINESS,
            "This godown holds none of this crop, so there are no bags to correct."),
    BAG_COUNT_CHANGED("BAG_COUNT_CHANGED", 409, ErrorCategory.BUSINESS,
            "The bag count has changed since you opened this. Check the new count and try again."),
    BAG_CORRECTION_NOT_FOUND("BAG_CORRECTION_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Bag count correction not found. It may belong to another firm."),
    BAG_CORRECTION_CANCELLED("BAG_CORRECTION_CANCELLED", 409, ErrorCategory.BUSINESS,
            "This bag count correction is already cancelled."),
    BAG_COUNT_BELOW_ZERO("BAG_COUNT_BELOW_ZERO", 409, ErrorCategory.BUSINESS,
            "Too few bags are left in the godown to cancel this. Correct the bag count instead."),

    // ---- expenses (PRD 15) ----------------------------------------------------------
    EXPENSE_NOT_FOUND("EXPENSE_NOT_FOUND", 404, ErrorCategory.CLIENT, "Expense not found. It may belong to another firm."),
    EXPENSE_CANCELLED("EXPENSE_CANCELLED", 409, ErrorCategory.BUSINESS, "This expense is cancelled."),
    EXPENSE_ALREADY_PAID("EXPENSE_ALREADY_PAID", 409, ErrorCategory.BUSINESS, "This expense is already paid."),
    EXPENSE_FROM_BILL("EXPENSE_FROM_BILL", 409, ErrorCategory.BUSINESS,
            "This expense came from a charge on a purchase or sale. Cancel the purchase or sale instead."),
    EXPENSE_ALREADY_ON_BILL("EXPENSE_ALREADY_ON_BILL", 409, ErrorCategory.BUSINESS,
            "This purchase or sale already carries this cost as a charge paid by the firm. Do not enter it again."),

    // ---- payments (PRD 12.2-12.3)-------------------------------------------------
    PAYMENT_NOT_FOUND("PAYMENT_NOT_FOUND", 404, ErrorCategory.CLIENT, "Payment not found. It may belong to another firm."),
    PAYMENT_CANCELLED("PAYMENT_CANCELLED", 409, ErrorCategory.BUSINESS, "This payment is already cancelled."),
    RECEIPT_NOT_FOUND("RECEIPT_NOT_FOUND", 404, ErrorCategory.CLIENT, "Receipt not found. It may belong to another firm."),
    RECEIPT_CANCELLED("RECEIPT_CANCELLED", 409, ErrorCategory.BUSINESS, "This receipt is already cancelled."),
    BILL_NOT_OPEN("BILL_NOT_OPEN", 409, ErrorCategory.BUSINESS,
            "This bill cannot take this amount: it belongs to someone else, is cancelled, or is already settled."),
    ALLOCATION_MORE_THAN_DUE("ALLOCATION_MORE_THAN_DUE", 409, ErrorCategory.BUSINESS,
            "This is more than is still due on the bill. Someone may have just paid it: open the form again."),
    ALLOCATION_MORE_THAN_PAYMENT("ALLOCATION_MORE_THAN_PAYMENT", 422, ErrorCategory.CLIENT,
            "The amounts applied to bills add up to more than the amount entered."),

    // ---- owner money and transfers between cash and bank (PRD 13.3) ------------------
    OWNER_MONEY_NOT_FOUND("OWNER_MONEY_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Owner money entry not found. It may belong to another firm."),
    OWNER_MONEY_CANCELLED("OWNER_MONEY_CANCELLED", 409, ErrorCategory.BUSINESS, "This owner money entry is already cancelled."),
    MONEY_TRANSFER_NOT_FOUND("MONEY_TRANSFER_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Transfer not found. It may belong to another firm."),
    MONEY_TRANSFER_CANCELLED("MONEY_TRANSFER_CANCELLED", 409, ErrorCategory.BUSINESS, "This transfer is already cancelled."),

    // ---- additional farmer deductions (PRD 12.4-12.6) ----------------------------------
    DEDUCTION_NOT_FOUND("DEDUCTION_NOT_FOUND", 404, ErrorCategory.CLIENT,
            "Deduction not found. It may belong to another firm."),
    DEDUCTION_NOT_PENDING("DEDUCTION_NOT_PENDING", 409, ErrorCategory.BUSINESS,
            "This deduction has already been approved or rejected."),
    DEDUCTION_NOT_APPROVED("DEDUCTION_NOT_APPROVED", 409, ErrorCategory.BUSINESS,
            "Only an approved deduction can be cancelled, and only once."),
    DEDUCTION_PURCHASE_NOT_OPEN("DEDUCTION_PURCHASE_NOT_OPEN", 409, ErrorCategory.BUSINESS,
            "The purchase must be a confirmed purchase of this farmer. If it was cancelled, reject this request."),
    DEDUCTION_MORE_THAN_DUE("DEDUCTION_MORE_THAN_DUE", 409, ErrorCategory.BUSINESS,
            "This is more than is still owed on the purchase. Leave the purchase out, or lower the amount."),
    PURCHASE_HAS_DEDUCTIONS("PURCHASE_HAS_DEDUCTIONS", 409, ErrorCategory.BUSINESS,
            "An approved deduction is linked to this purchase. Cancel the deduction first.");

    private final String code;
    private final int httpStatus;
    private final ErrorCategory category;
    private final String defaultMessage;

    MandiErrorCode(String code, int httpStatus, ErrorCategory category, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.category = category;
        this.defaultMessage = defaultMessage;
    }

    @Override public String code() { return code; }
    @Override public int httpStatus() { return httpStatus; }
    @Override public ErrorCategory category() { return category; }
    @Override public String defaultMessage() { return defaultMessage; }
    @Override public String key() { return name(); }
}
