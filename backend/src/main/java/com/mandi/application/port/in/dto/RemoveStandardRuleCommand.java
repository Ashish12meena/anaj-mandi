package com.mandi.application.port.in.dto;

import java.util.UUID;

public record RemoveStandardRuleCommand(long adminUserId, UUID mandiId, Kind kind, UUID ruleId) {

    public enum Kind {
        CHARGE, WEIGHT_RULE, ROUNDING_RULE, BAG_WEIGHT
    }
}
