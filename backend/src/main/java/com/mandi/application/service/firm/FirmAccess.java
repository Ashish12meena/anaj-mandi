package com.mandi.application.service.firm;

import org.springframework.stereotype.Service;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.enums.MembershipRole;

/**
 * Who may do what in a firm (PRD 4.6). A firm the user is not an active member of does not
 * exist for them (FIRM_NOT_FOUND), even when their session still names it. Call it inside the
 * use case's transaction.
 */
@Service
public class FirmAccess {

    private final FirmRepositoryPort firms;

    FirmAccess(FirmRepositoryPort firms) {
        this.firms = firms;
    }

    /** The member's role; NO_ACTIVE_FIRM when the session has no firm. */
    public MembershipRole roleOf(Long firmId, Long userId) {
        if (firmId == null) {
            throw ApiException.of(MandiErrorCode.NO_ACTIVE_FIRM);
        }
        return firms.findActiveRole(firmId, userId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    /** Settings and setup (firm, godowns, crops, mandis, users) are the owner's (PRD 4.6). */
    public void requireOwner(Long firmId, Long userId) {
        if (roleOf(firmId, userId) != MembershipRole.OWNER) {
            throw ApiException.of(MandiErrorCode.OWNER_ONLY);
        }
    }
}
