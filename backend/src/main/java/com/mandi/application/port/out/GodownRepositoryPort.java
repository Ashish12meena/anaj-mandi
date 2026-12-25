package com.mandi.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.firm.Godown;

/** A firm's godowns (db/migration/V1_02__firm.sql) and what they hold (stock_balances, db/migration/V1_09__stock.sql). */
public interface GodownRepositoryPort {

    /**
     * Saves and flushes, so a duplicate name fails here: throws GODOWN_NAME_TAKEN (the database
     * index godowns_name_uq, names compared without case) if another request took the name first.
     */
    Godown save(Godown godown);

    /** All godowns, active first; within them the default first, then by name. */
    List<Godown> findAll(long firmId);

    /** Active godowns, the default first, then by name. */
    List<Godown> findActive(long firmId);

    Optional<Godown> find(long firmId, UUID godownPublicId);

    /** The godown, locked until the transaction ends (deactivating waits for stock movements and back). */
    Optional<Godown> findForUpdate(long firmId, UUID godownPublicId);

    /** True if another godown of the firm (active or not) has this name, ignoring case. */
    boolean nameTaken(long firmId, String name, Long exceptGodownId);

    /**
     * Makes this godown the firm's only default godown. Runs as bulk updates: entities read
     * earlier in the transaction are flushed first and detached afterwards, so read again.
     */
    void makeDefault(long firmId, long godownId, long actorUserId, Instant at);

    /** Every godown + crop with stock above zero. */
    List<GodownStockView> findStock(long firmId);

    boolean holdsStock(long firmId, long godownId);
}
