package com.mandi.application.service.purchase;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.mandi.application.port.in.dto.SavePurchaseCommand.LineChoice;
import com.mandi.application.port.in.dto.SavePurchaseCommand.OneOff;

/** Whether saving a draft changes a calculated charge, which needs its own permission. Used by purchases and sales. */
public final class ChargeChanges {

    private ChargeChanges() {
    }

    /**
     * True when {@code after} overrides or removes a calculated charge in a way {@code before} did not. Changes
     * already saved on the draft may stay, and going back to the calculated amount is always allowed. One-off
     * lines are typed, not calculated, so they do not count.
     */
    public static boolean any(List<LineChoice> before, List<LineChoice> after, List<OneOff> oneOffs) {
        Set<String> typed = oneOffs.stream().map(OneOff::key).collect(Collectors.toSet());
        return after.stream()
                .filter(l -> !typed.contains(l.ruleId()))
                .anyMatch(l -> before.stream().noneMatch(b -> same(b, l)));
    }

    private static boolean same(LineChoice a, LineChoice b) {
        return a.ruleId().equals(b.ruleId()) && a.removed() == b.removed()
                && (a.overrideAmount() == null ? b.overrideAmount() == null
                        : b.overrideAmount() != null && a.overrideAmount().compareTo(b.overrideAmount()) == 0)
                && Objects.equals(a.overrideReason(), b.overrideReason());
    }
}
