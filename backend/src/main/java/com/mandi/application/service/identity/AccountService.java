package com.mandi.application.service.identity;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.mandi.application.mapper.IdentityResultMapper;
import com.mandi.application.port.in.ChangeMyPasswordUseCase;
import com.mandi.application.port.in.ConfirmMobileChangeUseCase;
import com.mandi.application.port.in.StartMobileChangeUseCase;
import com.mandi.application.port.in.UpdateMyProfileUseCase;
import com.mandi.application.port.in.dto.ChangeMyPasswordCommand;
import com.mandi.application.port.in.dto.ConfirmMobileChangeCommand;
import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.StartMobileChangeCommand;
import com.mandi.application.port.in.dto.UpdateMyProfileCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.PasswordHasherPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.port.out.UserSessionsPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.OtpPurpose;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.domain.policy.PasswordPolicy;

/**
 * My account (docs/plan.md): the signed-in user looks after their own account, owner or staff.
 *
 * <ul>
 *   <li>Profile: name (required) and contact details (email, alternate mobile, city, state, address;
 *       contact only, never verified or used to send anything, PRD 4.1).</li>
 *   <li>Password: the current one is required. A wrong one counts towards the login block, like a
 *       wrong password at login, so an open session cannot be used to guess it. The user's other
 *       sessions end; this one stays.</li>
 *   <li>Mobile number (the sign-in ID): the password, then a code sent to the new number
 *       (otp purpose change_mobile). The new number must not belong to another account.</li>
 * </ul>
 *
 * <p>Each change is in the audit log with no firm (it belongs to the person, not a firm).
 * Transactions are explicit for the same reason as {@link IdentityCommandService}: a wrong
 * password or code must be committed before the user is told no.
 */
@Service
class AccountService implements UpdateMyProfileUseCase, ChangeMyPasswordUseCase, StartMobileChangeUseCase,
        ConfirmMobileChangeUseCase {

    private static final String ENTITY = "user";
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserRepositoryPort users;
    private final FirmRepositoryPort firms;
    private final OtpIssuer otpIssuer;
    private final PasswordHasherPort hasher;
    private final UserSessionsPort sessions;
    private final AuditRecorder audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    AccountService(UserRepositoryPort users, FirmRepositoryPort firms, OtpIssuer otpIssuer, PasswordHasherPort hasher,
                   UserSessionsPort sessions, AuditRecorder audit, PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.firms = firms;
        this.otpIssuer = otpIssuer;
        this.hasher = hasher;
        this.sessions = sessions;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /** The result of a step whose failure must still be committed. */
    private record Attempt<T>(T value, ApiException error) {
        static <T> Attempt<T> ok(T value) {
            return new Attempt<>(value, null);
        }

        static <T> Attempt<T> fail(ApiException error) {
            return new Attempt<>(null, error);
        }

        T valueOrThrow() {
            if (error != null) {
                throw error;
            }
            return value;
        }
    }

    // ------------------------------------------------------------------ profile

    @Override
    public CurrentUserResult updateProfile(UpdateMyProfileCommand command) {
        List<FieldViolation> violations = new ArrayList<>();
        String name = clean(command.name());
        if (name == null) {
            violations.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Name is required."));
        }
        String email = clean(command.email());
        if (email != null && !EMAIL.matcher(email).matches()) {
            violations.add(new FieldViolation("email", FieldErrorCode.INVALID_FORMAT, "Enter an email such as name@example.com."));
        }
        String alternate = null;
        if (clean(command.alternateMobile()) != null) {
            alternate = MobileNumber.normalise(command.alternateMobile()).orElse(null);
            if (alternate == null) {
                violations.add(new FieldViolation("alternateMobile", FieldErrorCode.INVALID_FORMAT,
                        "Enter a 10-digit Indian mobile number."));
            }
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        String alternateMobile = alternate;
        return tx.execute(status -> {
            User user = user(command.userId());
            if (alternateMobile != null && alternateMobile.equals(user.getMobile())) {
                throw ApiException.invalid(List.of(new FieldViolation("alternateMobile", FieldErrorCode.INVALID_VALUE,
                        "The alternate number must be different from your mobile number.")));
            }
            Map<String, Object> before = new LinkedHashMap<>();
            Map<String, Object> after = new LinkedHashMap<>();
            change("name", user.getName(), name, before, after);
            change("email", user.getEmail(), email, before, after);
            change("alternateMobile", user.getAlternateMobile(), alternateMobile, before, after);
            change("city", user.getCity(), clean(command.city()), before, after);
            change("state", user.getState(), clean(command.state()), before, after);
            change("address", user.getAddress(), cleanText(command.address()), before, after);
            if (!after.isEmpty()) {
                user.setName(name);
                user.setEmail(email);
                user.setAlternateMobile(alternateMobile);
                user.setCity(clean(command.city()));
                user.setState(clean(command.state()));
                user.setAddress(cleanText(command.address()));
                users.save(user);
                audit.record(null, user.getId(), ENTITY, user.getId(), AuditAction.UPDATE, before, after, null);
            }
            return current(user, command.activeFirmId());
        });
    }

    // ------------------------------------------------------------------ password

    @Override
    public void changePassword(ChangeMyPasswordCommand command) {
        List<FieldViolation> violations = new ArrayList<>();
        if (command.currentPassword() == null || command.currentPassword().isEmpty()) {
            violations.add(new FieldViolation("currentPassword", FieldErrorCode.REQUIRED, "Enter your current password."));
        }
        if (PasswordPolicy.isTooShort(command.newPassword())) {
            violations.add(new FieldViolation("newPassword", FieldErrorCode.TOO_SHORT,
                    "Password must have at least " + PasswordPolicy.MIN_LENGTH + " characters."));
        } else if (PasswordPolicy.isTooLong(command.newPassword())) {
            violations.add(new FieldViolation("newPassword", FieldErrorCode.TOO_LONG,
                    "Password must have at most " + PasswordPolicy.MAX_LENGTH + " characters."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        String newHash = hasher.hash(command.newPassword());   // slow on purpose: outside the transaction
        Attempt<Boolean> attempt = tx.execute(status -> {
            ApiException refused = checkPassword(command.userId(), command.currentPassword());
            if (refused != null) {
                return Attempt.fail(refused);
            }
            User user = user(command.userId());
            user.changePassword(newHash);
            users.save(user);
            audit.record(null, user.getId(), ENTITY, user.getId(), AuditAction.UPDATE, null,
                    Map.of("password", "changed"), null);
            return Attempt.ok(true);
        });
        attempt.valueOrThrow();
        sessions.endOtherSessions(command.userId(), command.keepSessionId());
    }

    // ------------------------------------------------------------------ mobile number

    @Override
    public OtpSentResult startMobileChange(StartMobileChangeCommand command) {
        String newMobile = requireMobile(command.newMobile());
        if (command.password() == null || command.password().isEmpty()) {
            throw ApiException.invalid(List.of(new FieldViolation("password", FieldErrorCode.REQUIRED, "Enter your password.")));
        }
        Attempt<OtpIssuer.Issued> attempt = tx.execute(status -> {
            User user = user(command.userId());
            if (newMobile.equals(user.getMobile())) {
                return Attempt.fail(ApiException.of(MandiErrorCode.SAME_MOBILE));
            }
            ApiException refused = checkPassword(command.userId(), command.password());
            if (refused != null) {
                return Attempt.fail(refused);
            }
            if (users.findByMobile(newMobile).isPresent()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.MOBILE_IN_USE));
            }
            return Attempt.ok(otpIssuer.issue(newMobile, user.getId(), OtpPurpose.CHANGE_MOBILE));
        });
        return otpIssuer.send(attempt.valueOrThrow());
    }

    @Override
    public CurrentUserResult confirmMobileChange(ConfirmMobileChangeCommand command) {
        String newMobile = requireMobile(command.newMobile());
        Attempt<CurrentUserResult> attempt = tx.execute(status -> {
            User user = user(command.userId());
            OtpIssuer.Check check = otpIssuer.check(newMobile, OtpPurpose.CHANGE_MOBILE, command.code(), user.getId());
            if (check != OtpIssuer.Check.OK) {
                return Attempt.fail(OtpIssuer.toError(check));
            }
            if (users.findByMobileForUpdate(newMobile).isPresent()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.MOBILE_IN_USE));   // taken since the code was sent
            }
            String old = user.getMobile();
            user.setMobile(newMobile);
            if (newMobile.equals(user.getAlternateMobile())) {
                user.setAlternateMobile(null);   // users_alternate_mobile_ck: never the same as the mobile
            }
            users.save(user);
            audit.record(null, user.getId(), ENTITY, user.getId(), AuditAction.UPDATE,
                    Map.of("mobile", MobileNumber.masked(old)), Map.of("mobile", MobileNumber.masked(newMobile)), null);
            return Attempt.ok(current(user, command.activeFirmId()));
        });
        return attempt.valueOrThrow();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Inside a transaction: null when {@code password} is the user's; otherwise the error, the
     * wrong attempt already counted towards the login block.
     */
    private ApiException checkPassword(long userId, String password) {
        User user = users.findByMobileForUpdate(user(userId).getMobile()).orElseThrow();
        if (user.isLoginBlocked(clock.instant())) {
            return ApiException.of(MandiErrorCode.LOGIN_BLOCKED);
        }
        if (user.getPasswordHash() != null && hasher.matches(password, user.getPasswordHash())) {
            if (user.getFailedLoginCount() > 0) {
                user.recordSuccessfulLogin();   // the right password clears earlier wrong ones, as at login
                users.save(user);
            }
            return null;
        }
        boolean blocked = user.recordFailedLogin(clock.instant());
        users.save(user);
        if (blocked) {
            audit.record(null, user.getId(), ENTITY, user.getId(), AuditAction.LOGIN_BLOCKED, null,
                    Map.of("blockedUntil", user.getLoginBlockedUntil().toString()), null);
            return ApiException.of(MandiErrorCode.LOGIN_BLOCKED);
        }
        return ApiException.of(MandiErrorCode.WRONG_PASSWORD);
    }

    private User user(long userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.of(MandiErrorCode.USER_NOT_FOUND));
    }

    private CurrentUserResult current(User user, Long activeFirmId) {
        return IdentityResultMapper.toCurrentUser(user, firms.findOpenableFirms(user.getId()), activeFirmId,
                firmId -> firms.findPermissions(firmId, user.getId()));
    }

    private static String requireMobile(String input) {
        return MobileNumber.normalise(input).orElseThrow(() -> ApiException.invalid(List.of(
                new FieldViolation("newMobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."))));
    }

    private static void change(String field, Object old, Object now, Map<String, Object> before, Map<String, Object> after) {
        if (!Objects.equals(old, now)) {
            before.put(field, old);
            after.put(field, now);
        }
    }

    /** Trimmed, inner spaces collapsed; blank = null. */
    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip().replaceAll("\\s+", " ");
    }

    /** Trimmed, line breaks kept (an address); blank = null. */
    private static String cleanText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
