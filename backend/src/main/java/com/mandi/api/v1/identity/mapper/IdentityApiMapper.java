package com.mandi.api.v1.identity.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.identity.dto.request.UpdateProfileRequest;
import com.mandi.api.v1.identity.dto.request.ChangePasswordRequest;
import com.mandi.api.v1.identity.dto.request.StartMobileChangeRequest;
import com.mandi.api.v1.identity.dto.request.ConfirmMobileChangeRequest;
import com.mandi.application.port.in.dto.UpdateMyProfileCommand;
import com.mandi.application.port.in.dto.ChangeMyPasswordCommand;
import com.mandi.application.port.in.dto.StartMobileChangeCommand;
import com.mandi.application.port.in.dto.ConfirmMobileChangeCommand;
import com.mandi.api.v1.identity.dto.request.CompletePasswordResetRequest;
import com.mandi.api.v1.identity.dto.request.LogInRequest;
import com.mandi.api.v1.identity.dto.request.PasswordResetRequest;
import com.mandi.api.v1.identity.dto.request.ResendOtpRequest;
import com.mandi.api.v1.identity.dto.request.StartRegistrationRequest;
import com.mandi.api.v1.identity.dto.request.SwitchFirmRequest;
import com.mandi.api.v1.identity.dto.request.VerifyOtpRequest;
import com.mandi.api.v1.identity.dto.response.ActiveFirmResponse;
import com.mandi.api.v1.identity.dto.response.MeResponse;
import com.mandi.api.v1.identity.dto.response.MyFirmResponse;
import com.mandi.api.v1.identity.dto.response.OtpSentResponse;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.application.port.in.dto.ActiveFirmResult;
import com.mandi.application.port.in.dto.CurrentUserQuery;
import com.mandi.application.port.in.dto.CurrentUserResult;
import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.OtpSentResult;
import com.mandi.application.port.in.dto.RequestPasswordResetCommand;
import com.mandi.application.port.in.dto.ResendOtpCommand;
import com.mandi.application.port.in.dto.ResetPasswordCommand;
import com.mandi.application.port.in.dto.StartRegistrationCommand;
import com.mandi.application.port.in.dto.SwitchFirmCommand;
import com.mandi.application.port.in.dto.VerifyPasswordResetCommand;
import com.mandi.application.port.in.dto.VerifyRegistrationCommand;
import com.mandi.domain.enums.Permission;

/** Wire <-> command / result for login and the current user. Internal ids never reach a response. */
@Component
public class IdentityApiMapper {

    public StartRegistrationCommand toCommand(StartRegistrationRequest request) {
        return new StartRegistrationCommand(request.name(), request.mobile(), request.email(), request.password(),
                request.language());
    }

    public VerifyRegistrationCommand toRegistrationCommand(VerifyOtpRequest request) {
        return new VerifyRegistrationCommand(request.mobile(), request.code());
    }

    public VerifyPasswordResetCommand toPasswordResetCommand(VerifyOtpRequest request) {
        return new VerifyPasswordResetCommand(request.mobile(), request.code());
    }

    public ResendOtpCommand toCommand(ResendOtpRequest request) {
        return new ResendOtpCommand(request.mobile(), request.purpose());
    }

    public LogInCommand toCommand(LogInRequest request) {
        return new LogInCommand(request.mobile(), request.password());
    }

    public RequestPasswordResetCommand toCommand(PasswordResetRequest request) {
        return new RequestPasswordResetCommand(request.mobile());
    }

    public ResetPasswordCommand toCommand(CompletePasswordResetRequest request, SessionAuth.ResetTicket ticket) {
        return new ResetPasswordCommand(ticket.userId(), ticket.validUntil(), request.password());
    }

    public CurrentUserQuery toQuery(long userId, Long activeFirmId) {
        return new CurrentUserQuery(userId, activeFirmId);
    }

    public UpdateMyProfileCommand toCommand(UpdateProfileRequest r, long userId, Long activeFirmId) {
        return new UpdateMyProfileCommand(userId, activeFirmId, r.name(), r.email(), r.alternateMobile(), r.city(), r.state(),
                r.address());
    }

    public ChangeMyPasswordCommand toCommand(ChangePasswordRequest r, long userId, String sessionId) {
        return new ChangeMyPasswordCommand(userId, r.currentPassword(), r.newPassword(), sessionId);
    }

    public StartMobileChangeCommand toCommand(StartMobileChangeRequest r, long userId) {
        return new StartMobileChangeCommand(userId, r.newMobile(), r.password());
    }

    public ConfirmMobileChangeCommand toCommand(ConfirmMobileChangeRequest r, long userId, Long activeFirmId) {
        return new ConfirmMobileChangeCommand(userId, activeFirmId, r.newMobile(), r.code());
    }

    public SwitchFirmCommand toCommand(SwitchFirmRequest request, long userId) {
        return new SwitchFirmCommand(userId, request.firmId());
    }

    public OtpSentResponse toResponse(OtpSentResult result) {
        return new OtpSentResponse(result.maskedMobile(), result.resendAfterSeconds(), result.expiresInSeconds());
    }

    public MeResponse toResponse(CurrentUserResult result) {
        return new MeResponse(result.name(), result.mobile(), result.email(), result.alternateMobile(), result.city(),
                result.state(), result.address(), result.preferredLanguage(),
                result.firms().stream().map(f -> new MyFirmResponse(f.id(), f.name(), f.city(), f.role())).toList(),
                result.activeFirmId(), result.permissions().stream().sorted().map(Permission::key).toList());
    }

    public ActiveFirmResponse toResponse(ActiveFirmResult result) {
        return new ActiveFirmResponse(result.id(), result.name(), result.role());
    }
}
