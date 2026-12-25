package com.mandi.application.service.identity;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.mandi.application.mapper.IdentityResultMapper;
import com.mandi.application.port.in.CompleteFirstLoginUseCase;
import com.mandi.application.port.in.LogInUseCase;
import com.mandi.application.port.in.RequestPasswordResetUseCase;
import com.mandi.application.port.in.ResendOtpUseCase;
import com.mandi.application.port.in.ResetPasswordUseCase;
import com.mandi.application.port.in.StartFirstLoginUseCase;
import com.mandi.application.port.in.StartRegistrationUseCase;
import com.mandi.application.port.in.VerifyPasswordResetUseCase;
import com.mandi.application.port.in.VerifyRegistrationUseCase;
import com.mandi.application.port.in.dto.CompleteFirstLoginCommand;
import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.PasswordResetTicketResult;
import com.mandi.application.port.in.dto.RequestPasswordResetCommand;
import com.mandi.application.port.in.dto.ResendOtpCommand;
import com.mandi.application.port.in.dto.ResetPasswordCommand;
import com.mandi.application.port.in.dto.SignedInResult;
import com.mandi.application.port.in.dto.StartFirstLoginCommand;
import com.mandi.application.port.in.dto.StartRegistrationCommand;
import com.mandi.application.port.in.dto.VerifyPasswordResetCommand;
import com.mandi.application.port.in.dto.VerifyRegistrationCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.PasswordHasherPort;
import com.mandi.application.port.out.UserFirmView;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.port.out.UserSessionsPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.OtpPurpose;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.domain.policy.OtpPolicy;
import com.mandi.domain.policy.PasswordPolicy;

/**
 * Registration, login, forgotten password and a staff member's first sign-in (PRD 4.1;
 * db/migration/V1_01__identity.sql).
 *
 * <p>Transactions are explicit ({@link TransactionTemplate}) because two rules need the
 * transaction to <em>commit</em> before the user is told no: a wrong OTP must use up an
 * attempt, and a wrong password must count towards the login block. Each step therefore
 * returns an {@link Attempt}; the error is thrown only after the commit. The SMS is sent
 * after the commit too (docs/architecture.md 4.3).
 */
@Service
class IdentityCommandService implements StartRegistrationUseCase, VerifyRegistrationUseCase, LogInUseCase,
        ResendOtpUseCase, RequestPasswordResetUseCase, VerifyPasswordResetUseCase, ResetPasswordUseCase,
        StartFirstLoginUseCase, CompleteFirstLoginUseCase {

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

    private final UserRepositoryPort users;
    private final FirmRepositoryPort firms;
    private final OtpIssuer otpIssuer;
    private final PasswordHasherPort hasher;
    private final UserSessionsPort sessions;
    private final AuditRecorder audit;
    private final TransactionTemplate tx;
    private final Clock clock;

    /** A hash checked when the mobile is unknown, so "no such user" takes as long as "wrong password". */
    private volatile String timingHash;

    IdentityCommandService(UserRepositoryPort users, FirmRepositoryPort firms, OtpIssuer otpIssuer,
                           PasswordHasherPort hasher, UserSessionsPort sessions, AuditRecorder audit,
                           PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.firms = firms;
        this.otpIssuer = otpIssuer;
        this.hasher = hasher;
        this.sessions = sessions;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    // ------------------------------------------------------------------ registration

    @Override
    public OtpSentResult start(StartRegistrationCommand command) {
        List<FieldViolation> violations = new ArrayList<>();
        String mobile = MobileNumber.normalise(command.mobile()).orElse(null);
        if (mobile == null) {
            violations.add(new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."));
        }
        if (command.name() == null || command.name().isBlank()) {
            violations.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Name is required."));
        }
        checkPassword(command.password(), violations);
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        String passwordHash = hasher.hash(command.password());   // slow on purpose: outside the transaction

        OtpIssuer.Issued issued = tx.execute(status -> {
            User user = users.findByMobileForUpdate(mobile).orElseGet(User::new);
            if (user.isMobileVerified()) {
                throw ApiException.of(MandiErrorCode.MOBILE_ALREADY_REGISTERED);
            }
            // New, or an earlier registration that was never verified: the latest details win.
            user.setMobile(mobile);
            user.setName(command.name().strip());
            user.setEmail(blankToNull(command.email()));
            user.setPreferredLanguage(command.preferredLanguage() == null ? Language.EN : command.preferredLanguage());
            user.changePassword(passwordHash);
            User saved = users.save(user);
            return otpIssuer.issue(mobile, saved.getId(), OtpPurpose.REGISTER);
        });
        return otpIssuer.send(issued);
    }

    @Override
    public SignedInResult verify(VerifyRegistrationCommand command) {
        String mobile = requireMobile(command.mobile());
        Attempt<SignedInResult> attempt = tx.execute(status -> {
            Optional<User> found = users.findByMobileForUpdate(mobile);
            if (found.isEmpty()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.OTP_EXPIRED));   // nothing waiting for a code
            }
            User user = found.get();
            if (user.isMobileVerified()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.MOBILE_ALREADY_REGISTERED));
            }
            OtpIssuer.Check check = otpIssuer.check(mobile, OtpPurpose.REGISTER, command.code());
            if (check != OtpIssuer.Check.OK) {
                return Attempt.fail(OtpIssuer.toError(check));
            }
            Instant now = clock.instant();
            user.verifyMobile(now);
            user.recordSuccessfulLogin();
            users.save(user);
            firms.acceptInvites(user.getId(), now);   // a firm may have added this number before
            return Attempt.ok(signedIn(user, now));
        });
        return attempt.valueOrThrow();
    }

    // ------------------------------------------------------------------ login

    @Override
    public SignedInResult logIn(LogInCommand command) {
        Optional<String> mobile = MobileNumber.normalise(command.mobile());
        if (mobile.isEmpty() || command.password() == null) {
            hasher.matches(String.valueOf(command.password()), timingHash());
            throw ApiException.of(MandiErrorCode.INVALID_CREDENTIALS);
        }
        Attempt<SignedInResult> attempt = tx.execute(status -> {
            Instant now = clock.instant();
            Optional<User> found = users.findByMobileForUpdate(mobile.get());
            if (found.isEmpty()) {
                hasher.matches(command.password(), timingHash());
                return Attempt.fail(ApiException.of(MandiErrorCode.INVALID_CREDENTIALS));
            }
            User user = found.get();
            if (user.isLoginBlocked(now)) {
                return Attempt.fail(ApiException.of(MandiErrorCode.LOGIN_BLOCKED));
            }
            if (user.getPasswordHash() == null && firms.hasInvite(user.getId())) {
                hasher.matches(command.password(), timingHash());
                return Attempt.fail(ApiException.of(MandiErrorCode.FIRST_LOGIN_REQUIRED));
            }
            if (user.getPasswordHash() == null || !hasher.matches(command.password(), user.getPasswordHash())) {
                boolean blocked = user.recordFailedLogin(now);
                users.save(user);
                if (blocked) {
                    audit.record(null, user.getId(), "user", user.getId(), AuditAction.LOGIN_BLOCKED, null,
                            Map.of("blockedUntil", user.getLoginBlockedUntil().toString()), null);
                }
                return Attempt.fail(ApiException.of(blocked ? MandiErrorCode.LOGIN_BLOCKED : MandiErrorCode.INVALID_CREDENTIALS));
            }
            if (!user.isActive()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.ACCOUNT_DEACTIVATED));
            }
            if (!user.isMobileVerified()) {
                return Attempt.fail(ApiException.of(MandiErrorCode.MOBILE_NOT_VERIFIED));
            }
            user.recordSuccessfulLogin();
            users.save(user);
            return Attempt.ok(signedIn(user, now));
        });
        return attempt.valueOrThrow();
    }

    // ------------------------------------------------------------------ OTP resend

    @Override
    public OtpSentResult resend(ResendOtpCommand command) {
        String mobile = requireMobile(command.mobile());
        if (command.purpose() == OtpPurpose.RESET_PASSWORD) {
            return sendResetCode(mobile);
        }
        if (command.purpose() == OtpPurpose.STAFF_FIRST_LOGIN) {
            return sendFirstLoginCode(mobile);
        }
        if (command.purpose() != OtpPurpose.REGISTER) {
            throw ApiException.invalid(List.of(new FieldViolation("purpose", FieldErrorCode.INVALID_VALUE,
                    "Only REGISTER, RESET_PASSWORD and STAFF_FIRST_LOGIN codes can be sent again.")));
        }
        OtpIssuer.Issued issued = tx.execute(status -> {
            User user = users.findByMobile(mobile)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.USER_NOT_FOUND));
            if (user.isMobileVerified()) {
                throw ApiException.of(MandiErrorCode.MOBILE_ALREADY_REGISTERED);
            }
            return otpIssuer.issue(mobile, user.getId(), OtpPurpose.REGISTER);
        });
        return otpIssuer.send(issued);
    }

    // ------------------------------------------------------------------ forgotten password

    @Override
    public OtpSentResult request(RequestPasswordResetCommand command) {
        return sendResetCode(requireMobile(command.mobile()));
    }

    @Override
    public PasswordResetTicketResult verify(VerifyPasswordResetCommand command) {
        String mobile = requireMobile(command.mobile());
        Attempt<PasswordResetTicketResult> attempt = tx.execute(status -> {
            User user = users.findByMobile(mobile).filter(this::canResetPassword).orElse(null);
            if (user == null) {
                return Attempt.fail(ApiException.of(MandiErrorCode.USER_NOT_FOUND));
            }
            OtpIssuer.Check check = otpIssuer.check(mobile, OtpPurpose.RESET_PASSWORD, command.code());
            if (check != OtpIssuer.Check.OK) {
                return Attempt.fail(OtpIssuer.toError(check));
            }
            return Attempt.ok(new PasswordResetTicketResult(user.getId(), clock.instant().plus(OtpPolicy.VALIDITY)));
        });
        return attempt.valueOrThrow();
    }

    @Override
    public void reset(ResetPasswordCommand command) {
        if (command.userId() == null || command.ticketValidUntil() == null
                || !clock.instant().isBefore(command.ticketValidUntil())) {
            throw ApiException.of(MandiErrorCode.PASSWORD_RESET_NOT_VERIFIED);
        }
        List<FieldViolation> violations = new ArrayList<>();
        checkPassword(command.newPassword(), violations);
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        String passwordHash = hasher.hash(command.newPassword());
        tx.executeWithoutResult(status -> {
            User user = users.findById(command.userId())
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.USER_NOT_FOUND));
            user.changePassword(passwordHash);
            users.save(user);
        });
        sessions.endAllSessions(command.userId());   // a forgotten password may mean someone else knew it
    }

    // ------------------------------------------------------------------ first sign-in of added staff

    @Override
    public OtpSentResult start(StartFirstLoginCommand command) {
        return sendFirstLoginCode(requireMobile(command.mobile()));
    }

    @Override
    public SignedInResult complete(CompleteFirstLoginCommand command) {
        String mobile = requireMobile(command.mobile());
        List<FieldViolation> violations = new ArrayList<>();
        checkPassword(command.password(), violations);
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        String passwordHash = hasher.hash(command.password());   // slow on purpose: outside the transaction
        Attempt<SignedInResult> attempt = tx.execute(status -> {
            User user = users.findByMobileForUpdate(mobile).orElse(null);
            ApiException refused = firstLoginRefusal(user);
            if (refused != null) {
                return Attempt.fail(refused);
            }
            OtpIssuer.Check check = otpIssuer.check(mobile, OtpPurpose.STAFF_FIRST_LOGIN, command.code());
            if (check != OtpIssuer.Check.OK) {
                return Attempt.fail(OtpIssuer.toError(check));
            }
            Instant now = clock.instant();
            user.changePassword(passwordHash);
            user.verifyMobile(now);
            user.recordSuccessfulLogin();
            users.save(user);
            firms.acceptInvites(user.getId(), now);
            return Attempt.ok(signedIn(user, now));
        });
        return attempt.valueOrThrow();
    }

    private OtpSentResult sendFirstLoginCode(String mobile) {
        OtpIssuer.Issued issued = tx.execute(status -> {
            User user = users.findByMobile(mobile).orElse(null);
            ApiException refused = firstLoginRefusal(user);
            if (refused != null) {
                throw refused;
            }
            return otpIssuer.issue(mobile, user.getId(), OtpPurpose.STAFF_FIRST_LOGIN);
        });
        return otpIssuer.send(issued);
    }

    /** Why this number cannot use first sign-in, or null: it needs an invite and no account yet. */
    private ApiException firstLoginRefusal(User user) {
        if (user != null && user.isMobileVerified()) {
            return ApiException.of(MandiErrorCode.MOBILE_ALREADY_REGISTERED);
        }
        if (user != null && !user.isActive()) {
            return ApiException.of(MandiErrorCode.ACCOUNT_DEACTIVATED);
        }
        if (user == null || !firms.hasInvite(user.getId())) {
            return ApiException.of(MandiErrorCode.NO_INVITE);
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private OtpSentResult sendResetCode(String mobile) {
        OtpIssuer.Issued issued = tx.execute(status -> {
            User user = users.findByMobile(mobile).filter(this::canResetPassword)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.USER_NOT_FOUND));
            return otpIssuer.issue(mobile, user.getId(), OtpPurpose.RESET_PASSWORD);
        });
        return otpIssuer.send(issued);
    }

    private boolean canResetPassword(User user) {
        return user.isMobileVerified() && user.isActive();
    }

    /** Inside a transaction: the user is logged in; open the firm they used last, if any. */
    private SignedInResult signedIn(User user, Instant now) {
        List<UserFirmView> openable = firms.findOpenableFirms(user.getId());
        Long activeFirmId = openable.isEmpty() ? null : openable.getFirst().firmId();
        if (activeFirmId != null) {
            firms.touchMembership(activeFirmId, user.getId(), now);
        }
        return new SignedInResult(user.getId(), activeFirmId,
                IdentityResultMapper.toCurrentUser(user, openable, activeFirmId,
                        firmId -> firms.findPermissions(firmId, user.getId())));
    }

    private String timingHash() {
        String hash = timingHash;
        if (hash == null) {
            hash = hasher.hash("no-such-user-" + System.nanoTime());
            timingHash = hash;
        }
        return hash;
    }

    private static String requireMobile(String input) {
        return MobileNumber.normalise(input).orElseThrow(() -> ApiException.invalid(List.of(
                new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."))));
    }

    private static void checkPassword(String password, List<FieldViolation> violations) {
        if (PasswordPolicy.isTooShort(password)) {
            violations.add(new FieldViolation("password", FieldErrorCode.TOO_SHORT,
                    "Password must have at least " + PasswordPolicy.MIN_LENGTH + " characters."));
        } else if (PasswordPolicy.isTooLong(password)) {
            violations.add(new FieldViolation("password", FieldErrorCode.TOO_LONG,
                    "Password must have at most " + PasswordPolicy.MAX_LENGTH + " characters."));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
