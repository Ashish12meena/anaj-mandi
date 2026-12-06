package com.mandi.api.v1.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.identity.dto.request.CompleteFirstLoginRequest;
import com.mandi.api.v1.identity.dto.request.CompletePasswordResetRequest;
import com.mandi.api.v1.identity.dto.request.LogInRequest;
import com.mandi.api.v1.identity.dto.request.PasswordResetRequest;
import com.mandi.api.v1.identity.dto.request.ResendOtpRequest;
import com.mandi.api.v1.identity.dto.request.StartFirstLoginRequest;
import com.mandi.api.v1.identity.dto.request.StartRegistrationRequest;
import com.mandi.api.v1.identity.dto.request.VerifyOtpRequest;
import com.mandi.api.v1.identity.dto.response.MeResponse;
import com.mandi.api.v1.identity.dto.response.OtpSentResponse;
import com.mandi.api.v1.identity.mapper.IdentityApiMapper;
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
import com.mandi.application.port.in.dto.PasswordResetTicketResult;
import com.mandi.application.port.in.dto.SignedInResult;
import com.mandi.application.port.in.dto.StartFirstLoginCommand;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Registration, login, logout, forgotten password and the first sign-in of added staff (PRD 4.1). Open without login; every
 * POST still needs the CSRF header (infrastructure.config.SecurityConfig).
 * Mobile numbers are never logged in full.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final StartRegistrationUseCase startRegistration;
    private final VerifyRegistrationUseCase verifyRegistration;
    private final ResendOtpUseCase resendOtp;
    private final LogInUseCase logIn;
    private final RequestPasswordResetUseCase requestPasswordReset;
    private final VerifyPasswordResetUseCase verifyPasswordReset;
    private final ResetPasswordUseCase resetPassword;
    private final StartFirstLoginUseCase startFirstLogin;
    private final CompleteFirstLoginUseCase completeFirstLogin;
    private final SessionAuth session;
    private final IdentityApiMapper mapper;

    public AuthController(StartRegistrationUseCase startRegistration, VerifyRegistrationUseCase verifyRegistration,
                          ResendOtpUseCase resendOtp, LogInUseCase logIn,
                          RequestPasswordResetUseCase requestPasswordReset,
                          VerifyPasswordResetUseCase verifyPasswordReset, ResetPasswordUseCase resetPassword,
                          StartFirstLoginUseCase startFirstLogin, CompleteFirstLoginUseCase completeFirstLogin,
                          SessionAuth session, IdentityApiMapper mapper) {
        this.startRegistration = startRegistration;
        this.verifyRegistration = verifyRegistration;
        this.resendOtp = resendOtp;
        this.logIn = logIn;
        this.requestPasswordReset = requestPasswordReset;
        this.verifyPasswordReset = verifyPasswordReset;
        this.resetPassword = resetPassword;
        this.startFirstLogin = startFirstLogin;
        this.completeFirstLogin = completeFirstLogin;
        this.session = session;
        this.mapper = mapper;
    }

    @PostMapping("/register")
    @Operation(summary = "Start registration: save the details and send an OTP to the mobile number")
    public ResponseEntity<ApiEnvelope<OtpSentResponse>> register(@Valid @RequestBody StartRegistrationRequest request) {
        return Responses.ok(mapper.toResponse(startRegistration.start(mapper.toCommand(request))));
    }

    @PostMapping("/register/verify")
    @Operation(summary = "Finish registration with the OTP; the user is logged in")
    public ResponseEntity<ApiEnvelope<MeResponse>> verifyRegistration(@Valid @RequestBody VerifyOtpRequest request,
                                                                      HttpServletRequest http, HttpServletResponse response) {
        SignedInResult result = verifyRegistration.verify(mapper.toRegistrationCommand(request));
        session.signIn(result.userId(), result.activeFirmId(), http, response);
        log.info("Registration verified");
        return Responses.ok(mapper.toResponse(result.user()));
    }

    @PostMapping("/otp/resend")
    @Operation(summary = "Send the registration or password-reset code again")
    public ResponseEntity<ApiEnvelope<OtpSentResponse>> resend(@Valid @RequestBody ResendOtpRequest request) {
        return Responses.ok(mapper.toResponse(resendOtp.resend(mapper.toCommand(request))));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with mobile number and password; opens the firm used last")
    public ResponseEntity<ApiEnvelope<MeResponse>> logIn(@Valid @RequestBody LogInRequest request,
                                                         HttpServletRequest http, HttpServletResponse response) {
        SignedInResult result = logIn.logIn(mapper.toCommand(request));
        session.signIn(result.userId(), result.activeFirmId(), http, response);
        return Responses.ok(mapper.toResponse(result.user()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Log out of this browser")
    public ResponseEntity<Void> logOut(HttpServletRequest http) {
        session.signOut(http);
        return Responses.noContent();
    }

    @PostMapping("/password-reset")
    @Operation(summary = "Forgotten password: send an OTP to the registered mobile number")
    public ResponseEntity<ApiEnvelope<OtpSentResponse>> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        return Responses.ok(mapper.toResponse(requestPasswordReset.request(mapper.toCommand(request))));
    }

    @PostMapping("/password-reset/verify")
    @Operation(summary = "Forgotten password: check the OTP; the new password may then be set in this session")
    public ResponseEntity<Void> verifyPasswordReset(@Valid @RequestBody VerifyOtpRequest request, HttpServletRequest http) {
        PasswordResetTicketResult ticket = verifyPasswordReset.verify(mapper.toPasswordResetCommand(request));
        session.storeResetTicket(http, ticket.userId(), ticket.validUntil());
        return Responses.noContent();
    }

    @PostMapping("/password-reset/complete")
    @Operation(summary = "Forgotten password: set the new password; every session of the user ends")
    public ResponseEntity<Void> completePasswordReset(@Valid @RequestBody CompletePasswordResetRequest request,
                                                      HttpServletRequest http) {
        resetPassword.reset(mapper.toCommand(request, session.resetTicket(http)));
        session.clearResetTicket(http);
        log.info("Password reset completed");
        return Responses.noContent();
    }

    @PostMapping("/first-login")
    @Operation(summary = "First sign-in of a person a firm has added: send an OTP to their mobile number")
    public ResponseEntity<ApiEnvelope<OtpSentResponse>> startFirstLogin(@Valid @RequestBody StartFirstLoginRequest request) {
        return Responses.ok(mapper.toResponse(startFirstLogin.start(new StartFirstLoginCommand(request.mobile()))));
    }

    @PostMapping("/first-login/complete")
    @Operation(summary = "First sign-in: check the OTP and set the person's own password; they are logged in")
    public ResponseEntity<ApiEnvelope<MeResponse>> completeFirstLogin(@Valid @RequestBody CompleteFirstLoginRequest request,
                                                                      HttpServletRequest http, HttpServletResponse response) {
        SignedInResult result = completeFirstLogin.complete(
                new CompleteFirstLoginCommand(request.mobile(), request.code(), request.password()));
        session.signIn(result.userId(), result.activeFirmId(), http, response);
        log.info("First sign-in completed");
        return Responses.ok(mapper.toResponse(result.user()));
    }
}
