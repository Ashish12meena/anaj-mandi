package com.mandi.domain.entity.stock;

import java.io.Serializable;
import java.util.Objects;

/** Primary key of {@link StockBalance}: one row per firm + godown + crop. */
public class StockBalanceId implements Serializable {

    private Long firmId;
    private Long godownId;
    private Long cropId;

    protected StockBalanceId() {
    }

    public StockBalanceId(Long firmId, Long godownId, Long cropId) {
        this.firmId = firmId;
        this.godownId = godownId;
        this.cropId = cropId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StockBalanceId that
                && Objects.equals(firmId, that.firmId)
                && Objects.equals(godownId, that.godownId)
                && Objects.equals(cropId, that.cropId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(firmId, godownId, cropId);
    }
}
