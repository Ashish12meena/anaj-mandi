package com.mandi.api.v1.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.admin.dto.response.AdminResponse;
import com.mandi.api.v1.admin.mapper.AdminApiMapper;
import com.mandi.api.v1.identity.dto.request.LogInRequest;
import com.mandi.application.port.in.AdminLogInUseCase;
import com.mandi.application.port.in.GetCurrentAdminUseCase;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.AdminResult;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Platform administrator log in, log out and "who am I" (PRD 4.8). The admin session is separate
 * from a firm user's: it opens only {@code /api/v1/admin/**} (SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin")
public class AdminAuthController {

    private final AdminLogInUseCase logIn;
    private final GetCurrentAdminUseCase currentAdmin;
    private final SessionAuth session;
    private final AdminApiMapper mapper;

    public AdminAuthController(AdminLogInUseCase logIn, GetCurrentAdminUseCase currentAdmin, SessionAuth session,
                               AdminApiMapper mapper) {
        this.logIn = logIn;
        this.currentAdmin = currentAdmin;
        this.session = session;
        this.mapper = mapper;
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Administrator log in with mobile number and password (NOT_PLATFORM_ADMIN for other accounts)")
    public ResponseEntity<ApiEnvelope<AdminResponse>> logIn(@Valid @RequestBody LogInRequest request,
                                                            HttpServletRequest http, HttpServletResponse response) {
        AdminResult admin = logIn.logIn(mapper.toCommand(request));
        session.signInAdmin(admin.userId(), http, response);
        return Responses.ok(mapper.toResponse(admin));
    }

    @PostMapping("/auth/logout")
    @Operation(summary = "Administrator log out of this browser")
    public ResponseEntity<Void> logOut(HttpServletRequest http) {
        session.signOut(http);
        return Responses.noContent();
    }

    @GetMapping("/me")
    @Operation(summary = "The administrator of this session")
    public ResponseEntity<ApiEnvelope<AdminResponse>> me() {
        return Responses.ok(mapper.toResponse(currentAdmin.get(new AdminQuery(session.requireUserId()))));
    }
}
