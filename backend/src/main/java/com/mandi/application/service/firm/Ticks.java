package com.mandi.application.service.firm;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.domain.enums.Permission;

/** Reading a set of ticks sent by a screen, and writing one for the audit log. */
final class Ticks {

    private static final String FIELD = "permissions";

    private Ticks() {
    }

    /** The permissions; adds to {@code problems} an unknown key, or one ticked without the "see" it needs. */
    static Set<Permission> read(List<String> keys, List<FieldViolation> problems) {
        Set<Permission> ticks = EnumSet.noneOf(Permission.class);
        if (keys == null) {
            problems.add(new FieldViolation(FIELD, FieldErrorCode.REQUIRED, "Send the ticked permissions."));
            return ticks;
        }
        List<String> unknown = new ArrayList<>();
        for (String key : keys) {
            Permission.fromKey(key).ifPresentOrElse(ticks::add, () -> unknown.add(key));
        }
        if (!unknown.isEmpty()) {
            problems.add(new FieldViolation(FIELD, FieldErrorCode.INVALID_VALUE, "There is no such permission: " + String.join(", ", unknown) + "."));
        }
        Permission.missingRequirements(ticks).forEach(p -> problems.add(new FieldViolation(FIELD, FieldErrorCode.INVALID_VALUE,
                p.key() + " needs " + p.requires().key() + ".")));
        return ticks;
    }

    /** In the order of the list, for the audit log. */
    static String text(Collection<Permission> ticks) {
        return ticks.stream().sorted().map(Permission::key).collect(Collectors.joining(", "));
    }
}
