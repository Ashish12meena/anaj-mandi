package com.mandi.application.service.stock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.out.StockRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.StockSourceType;
import com.mandi.domain.policy.StockValuation;

/**
 * The only way into {@code stock_movements} and {@code stock_balances} (docs/architecture.md 3.4).
 *
 * <p>Every movement locks its godown + crop balance first, in the same transaction. Stock coming in
 * is valued at its own cost and the balance keeps a weighted average cost per kg. Quantity never goes
 * below zero (STOCK_NOT_ENOUGH). Movements are never changed: a cancellation adds a 'reversal'
 * movement on the original date.
 */
@Service
public class StockLedger {

    private final StockRepositoryPort stock;

    StockLedger(StockRepositoryPort stock) {
        this.stock = stock;
    }

    /** Stock coming in (opening, purchase receipt, transfer in) at {@code costPerKg}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement stockIn(long firmId, long godownId, long cropId, LocalDate date, MovementType type,
                                 BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg,
                                 StockSourceType sourceType, long sourceId, Long userId) {
        if (quantityKg == null || costPerKg == null) {
            throw new IllegalArgumentException("Stock in needs a quantity and a cost");
        }
        return stockIn(firmId, godownId, cropId, date, type, quantityKg, bagCount, costPerKg, value(quantityKg, costPerKg),
                sourceType, sourceId, userId);
    }

    /**
     * Stock coming in at an exact value, e.g. a purchase received in full enters at its gross amount
     * (PRD 11.3), not at quantity x a cost per kg rounded to 6 places, so the stock in transit it
     * clears comes to exactly zero.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement stockIn(long firmId, long godownId, long cropId, LocalDate date, MovementType type,
                                 BigDecimal quantityKg, Integer bagCount, BigDecimal costPerKg, BigDecimal totalCost,
                                 StockSourceType sourceType, long sourceId, Long userId) {
        Objects.requireNonNull(date, "date");
        if (quantityKg == null || quantityKg.signum() <= 0 || costPerKg == null || costPerKg.signum() < 0
                || totalCost == null || totalCost.signum() < 0) {
            throw new IllegalArgumentException("Stock in needs a quantity above zero and a cost of zero or more");
        }
        StockBalance balance = stock.lockBalance(firmId, godownId, cropId);
        StockMovement movement = new StockMovement();
        movement.setFirmId(firmId);
        movement.setGodownId(godownId);
        movement.setCropId(cropId);
        movement.setMovementDate(date);
        movement.setMovementType(type);
        movement.setQuantityKg(quantityKg);
        movement.setBagCount(bagCount);
        movement.setCostPerKg(costPerKg);
        movement.setTotalCost(totalCost.setScale(2, RoundingMode.UNNECESSARY));
        movement.setSourceType(sourceType);
        movement.setSourceId(sourceId);
        movement.setCreatedBy(userId);
        movement = stock.saveMovement(movement);
        apply(balance, movement);
        return movement;
    }

    /** What a godown holds of a crop: quantity, value and average cost per kg (zero when nothing). */
    public record Holding(BigDecimal quantityKg, BigDecimal totalValue, BigDecimal avgCostPerKg) {

        static Holding of(StockBalance b) {
            return new Holding(b.getQuantityKg(), b.getTotalValue(), b.getAvgCostPerKg());
        }

        static final Holding NONE = new Holding(BigDecimal.ZERO.setScale(3), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO);
    }

    /** The holding as it is now, not locked: for showing (the sale screen), never for deciding. */
    public Holding holding(long firmId, long godownId, long cropId) {
        return stock.findBalance(firmId, godownId, cropId).map(Holding::of).orElse(Holding.NONE);
    }

    /**
     * The holding, locked until the transaction ends: a sale is checked and costed against it, and no
     * other movement of this godown + crop can change it before the sale's own movement goes out.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Holding lockHolding(long firmId, long godownId, long cropId) {
        return Holding.of(stock.lockBalance(firmId, godownId, cropId));
    }

    /**
     * Stock going out (sale dispatch, transfer out) at the current average cost, valued by
     * {@link StockValuation}: taking out all that is left takes all of its value. Refused with
     * STOCK_NOT_ENOUGH when the godown holds less (PRD 11.6). The movement is stored negative.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement stockOut(long firmId, long godownId, long cropId, LocalDate date, MovementType type,
                                  BigDecimal quantityKg, Integer bagCount, StockSourceType sourceType, long sourceId,
                                  Long userId) {
        Objects.requireNonNull(date, "date");
        if (quantityKg == null || quantityKg.signum() <= 0) {
            throw new IllegalArgumentException("Stock out needs a quantity above zero");
        }
        StockBalance balance = stock.lockBalance(firmId, godownId, cropId);
        if (balance.getQuantityKg().compareTo(quantityKg) < 0) {
            throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
        }
        BigDecimal value = StockValuation.outValue(quantityKg, balance.getQuantityKg(), balance.getTotalValue(),
                balance.getAvgCostPerKg());
        StockMovement movement = new StockMovement();
        movement.setFirmId(firmId);
        movement.setGodownId(godownId);
        movement.setCropId(cropId);
        movement.setMovementDate(date);
        movement.setMovementType(type);
        movement.setQuantityKg(quantityKg.negate());
        movement.setBagCount(bagCount == null ? null : -bagCount);
        movement.setCostPerKg(balance.getAvgCostPerKg());
        movement.setTotalCost(value.negate());
        movement.setSourceType(sourceType);
        movement.setSourceId(sourceId);
        movement.setCreatedBy(userId);
        movement = stock.saveMovement(movement);
        apply(balance, movement);
        return movement;
    }

    /** Takes back what a record brought in; refused when that much is no longer in the godown. */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement reverse(long firmId, StockSourceType sourceType, long sourceId, Long userId) {
        StockMovement original = stock.findMovement(firmId, sourceType, sourceId)
                .orElseThrow(() -> new IllegalStateException("No stock movement for " + sourceType + " " + sourceId));
        StockBalance balance = stock.lockBalance(firmId, original.getGodownId(), original.getCropId());
        if (balance.getQuantityKg().add(original.getQuantityKg().negate()).signum() < 0) {
            throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
        }
        return reversal(firmId, sourceType, sourceId, original, balance, userId);
    }

    /**
     * Takes back every movement a record made, e.g. a transfer's out and in. The balances are locked
     * in godown + crop order first, so two cancellations never wait on each other; refused with
     * STOCK_NOT_ENOUGH, and nothing changes, if any godown no longer holds what came into it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<StockMovement> reverseAll(long firmId, StockSourceType sourceType, long sourceId, Long userId) {
        List<StockMovement> originals = stock.findMovements(firmId, sourceType, sourceId).stream()
                .sorted(Comparator.comparing(StockMovement::getGodownId).thenComparing(StockMovement::getCropId))
                .toList();
        if (originals.isEmpty()) {
            throw new IllegalStateException("No stock movement for " + sourceType + " " + sourceId);
        }
        List<StockBalance> balances = new ArrayList<>();
        for (StockMovement original : originals) {
            StockBalance balance = stock.lockBalance(firmId, original.getGodownId(), original.getCropId());
            if (balance.getQuantityKg().add(original.getQuantityKg().negate()).signum() < 0) {
                throw ApiException.of(MandiErrorCode.STOCK_NOT_ENOUGH);
            }
            balances.add(balance);
        }
        List<StockMovement> reversals = new ArrayList<>();
        for (int i = 0; i < originals.size(); i++) {
            reversals.add(reversal(firmId, sourceType, sourceId, originals.get(i), balances.get(i), userId));
        }
        return reversals;
    }

    private StockMovement reversal(long firmId, StockSourceType sourceType, long sourceId, StockMovement original,
                                   StockBalance balance, Long userId) {
        StockMovement reversal = new StockMovement();
        reversal.setFirmId(firmId);
        reversal.setGodownId(original.getGodownId());
        reversal.setCropId(original.getCropId());
        reversal.setMovementDate(original.getMovementDate());
        reversal.setMovementType(MovementType.REVERSAL);
        reversal.setQuantityKg(original.getQuantityKg().negate());
        reversal.setBagCount(original.getBagCount() == null ? null : -original.getBagCount());
        reversal.setCostPerKg(original.getCostPerKg());
        reversal.setTotalCost(original.getTotalCost().negate());
        reversal.setSourceType(sourceType);
        reversal.setSourceId(sourceId);
        reversal.setReversesMovementId(original.getId());
        reversal.setCreatedBy(userId);
        reversal = stock.saveMovement(reversal);
        apply(balance, reversal);
        return reversal;
    }

    /** Whether the godown still holds what this record brought in (so it can be reversed). */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean canReverse(long firmId, StockSourceType sourceType, long sourceId) {
        return stock.findMovement(firmId, sourceType, sourceId)
                .map(m -> stock.findBalance(firmId, m.getGodownId(), m.getCropId())
                        .map(b -> b.getQuantityKg().compareTo(m.getQuantityKg()) >= 0)
                        .orElse(false))
                .orElse(false);
    }

    /** Value of a quantity at a cost, in rupees and paise. */
    public static BigDecimal value(BigDecimal quantityKg, BigDecimal costPerKg) {
        return quantityKg.multiply(costPerKg).setScale(2, RoundingMode.HALF_UP);
    }

    private void apply(StockBalance balance, StockMovement movement) {
        BigDecimal quantity = balance.getQuantityKg().add(movement.getQuantityKg());
        BigDecimal value = balance.getTotalValue().add(movement.getTotalCost());
        int bags = Math.max(0, balance.getBagCount() + (movement.getBagCount() == null ? 0 : movement.getBagCount()));
        if (quantity.signum() == 0) {
            value = BigDecimal.ZERO.setScale(2);
            bags = 0;
        }
        balance.setQuantityKg(quantity);
        balance.setTotalValue(value);
        balance.setBagCount(bags);
        balance.setAvgCostPerKg(quantity.signum() == 0 || value.signum() <= 0
                ? BigDecimal.ZERO
                : value.divide(quantity, 6, RoundingMode.HALF_UP));
        balance.setUpdatedAt(Instant.now());
        stock.saveBalance(balance);
    }
}
