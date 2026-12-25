package com.mandi.application.service.expense;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ListExpenseCategoriesUseCase;
import com.mandi.application.port.in.ListExpensesUseCase;
import com.mandi.application.port.in.dto.ExpenseCategoriesQuery;
import com.mandi.application.port.in.dto.ExpenseCategoriesResult;
import com.mandi.application.port.in.dto.ExpenseCategoryOptionResult;
import com.mandi.application.port.in.dto.ExpenseListResult;
import com.mandi.application.port.in.dto.ExpensesQuery;
import com.mandi.application.port.out.ExpensePage;
import com.mandi.application.port.out.ExpenseSearchCriteria;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.enums.ExpensePaymentStatus;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.RecordStatus;

/** Reading expenses (PRD 15, 19.5) and the firm's expense categories (PRD 15.2). Each action needs its permission. */
@Service
class ExpenseQueryService implements ListExpensesUseCase, ListExpenseCategoriesUseCase {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    /** The seeded categories in their order, then the firm's own by name. */
    private static final Comparator<ExpenseCategory> CATEGORY_ORDER = Comparator
            .comparing((ExpenseCategory c) -> c.getSystemKey() == null ? Integer.MAX_VALUE : c.getSystemKey().ordinal())
            .thenComparing(c -> c.getNameEn().toLowerCase(Locale.ROOT));

    private final MoneyRepositoryPort money;
    private final LedgerRepositoryPort ledger;
    private final ExpenseViews views;
    private final FirmAccess access;

    ExpenseQueryService(MoneyRepositoryPort money, LedgerRepositoryPort ledger, ExpenseViews views, FirmAccess access) {
        this.money = money;
        this.ledger = ledger;
        this.views = views;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseListResult list(ExpensesQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.EXPENSE_VIEW);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);
        BigDecimal none = BigDecimal.ZERO.setScale(2);

        // A filter on something the firm does not have matches nothing.
        Optional<Long> categoryId = q.categoryId() == null ? Optional.empty()
                : ledger.findCategory(firmId, q.categoryId()).map(ExpenseCategory::getId);
        Optional<Long> accountId = q.moneyAccountId() == null ? Optional.empty()
                : ledger.findMoneyAccount(firmId, q.moneyAccountId()).map(MoneyAccount::getId);
        if ((q.categoryId() != null && categoryId.isEmpty()) || (q.moneyAccountId() != null && accountId.isEmpty())) {
            return new ExpenseListResult(List.of(), 0, page, size, none, none, 0);
        }
        ExpensePaymentStatus paymentStatus = null;
        RecordStatus status = null;
        if (q.state() != null) {
            switch (q.state()) {
                case PAID -> {
                    paymentStatus = ExpensePaymentStatus.PAID;
                    status = RecordStatus.ACTIVE;
                }
                case UNPAID -> {
                    paymentStatus = ExpensePaymentStatus.UNPAID;
                    status = RecordStatus.ACTIVE;
                }
                case CANCELLED -> status = RecordStatus.CANCELLED;
            }
        }
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        ExpensePage found = money.searchExpenses(firmId, new ExpenseSearchCriteria(q.from(), q.to(), categoryId.orElse(null),
                search, accountId.orElse(null), paymentStatus, status, page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        return new ExpenseListResult(views.all(firmId, found.items()), found.total(), page, size,
                found.activeAmount(), found.unpaidAmount(), found.unpaidCount());
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseCategoriesResult list(ExpenseCategoriesQuery q) {
        access.roleOf(q.firmId(), q.actorUserId());
        return new ExpenseCategoriesResult(ledger.findCategories(q.firmId()).stream().sorted(CATEGORY_ORDER)
                .map(c -> new ExpenseCategoryOptionResult(c.getPublicId(), c.getNameEn(), c.getNameHi(), c.getSystemKey(),
                        c.isActive()))
                .toList());
    }
}
