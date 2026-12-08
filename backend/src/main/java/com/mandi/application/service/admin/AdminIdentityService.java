package com.mandi.application.service.admin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.AdminLogInUseCase;
import com.mandi.application.port.in.BootstrapPlatformAdminUseCase;
import com.mandi.application.port.in.GetCurrentAdminUseCase;
import com.mandi.application.port.in.LogInUseCase;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.AdminResult;
import com.mandi.application.port.in.dto.BootstrapAdminCommand;
import com.mandi.application.port.in.dto.BootstrapAdminResult;
import com.mandi.application.port.in.dto.BootstrapAdminResult.Outcome;
import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.SignedInResult;
import com.mandi.application.port.out.PlatformAdminRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.identity.PlatformAdmin;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.policy.MobileNumber;

/**
 * Platform administrators: log in, who is logged in, and the first administrator (PRD 4.8;
 * docs/plan.md "Platform admin area").
 *
 * <p>An administrator is a registered user with an active {@code platform_admins} row. Log in
 * checks the password exactly like the firm log in (same block after repeated failures), then
 * refuses anyone who is not an administrator, so the admin session is never opened for them.
 */
@Service
class AdminIdentityService implements AdminLogInUseCase, GetCurrentAdminUseCase, BootstrapPlatformAdminUseCase {

    private final LogInUseCase logIn;
    private final PlatformAdminRepositoryPort admins;
    private final UserRepositoryPort users;
    private final AdminAccess access;
    private final AuditRecorder audit;

    AdminIdentityService(LogInUseCase logIn, PlatformAdminRepositoryPort admins, UserRepositoryPort users,
                         AdminAccess access, AuditRecorder audit) {
        this.logIn = logIn;
        this.admins = admins;
        this.users = users;
        this.access = access;
        this.audit = audit;
    }

    @Override
    public AdminResult logIn(LogInCommand command) {
        SignedInResult signedIn = logIn.logIn(command);
        access.requireAdmin(signedIn.userId());
        return new AdminResult(signedIn.userId(), signedIn.user().name(), signedIn.user().mobile());
    }

    @Override
    @Transactional(readOnly = true)
    public AdminResult get(AdminQuery query) {
        access.requireAdmin(query.adminUserId());
        User user = users.findById(query.adminUserId()).orElseThrow(() -> ApiException.of(MandiErrorCode.NOT_PLATFORM_ADMIN));
        return new AdminResult(user.getId(), user.getName(), user.getMobile());
    }

    @Override
    @Transactional
    public BootstrapAdminResult bootstrap(BootstrapAdminCommand command) {
        if (command.mobile() == null || command.mobile().isBlank()) {
            return new BootstrapAdminResult(Outcome.OFF);
        }
        if (admins.anyExists()) {
            return new BootstrapAdminResult(Outcome.ADMIN_EXISTS);
        }
        Optional<String> mobile = MobileNumber.normalise(command.mobile());
        if (mobile.isEmpty()) {
            return new BootstrapAdminResult(Outcome.INVALID_MOBILE);
        }
        Optional<User> user = users.findByMobile(mobile.get()).filter(User::isMobileVerified);
        if (user.isEmpty()) {
            return new BootstrapAdminResult(Outcome.USER_NOT_REGISTERED);
        }
        PlatformAdmin admin = new PlatformAdmin();
        admin.setUserId(user.get().getId());
        admins.save(admin);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("isActive", true);
        after.put("source", "ADMIN_BOOTSTRAP_MOBILE");
        audit.record(null, user.get().getId(), "platform_admin", user.get().getId(), AuditAction.ADMIN_CHANGE,
                null, after, "First administrator, set at start-up");
        return new BootstrapAdminResult(Outcome.CREATED);
    }
}
