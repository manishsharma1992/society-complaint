package com.mycity.runwal.identity.interfaces.rest;

import com.mycity.runwal.identity.application.command.RequestOtpCommand;
import com.mycity.runwal.identity.application.command.StartWhatsAppLoginCommand;
import com.mycity.runwal.identity.application.command.VerifyOtpCommand;
import com.mycity.runwal.identity.application.query.OtpSentView;
import com.mycity.runwal.identity.application.query.SessionView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStartedView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStatusView;
import com.mycity.runwal.identity.application.service.OtpLoginService;
import com.mycity.runwal.identity.application.service.WhatsAppLoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Phone + OTP login: request a code, then exchange it for a login token. */
@RestController
@RequestMapping("/login")
class LoginController {

    private final OtpLoginService loginService;
    private final WhatsAppLoginService whatsAppLogin;

    LoginController(OtpLoginService loginService, WhatsAppLoginService whatsAppLogin) {
        this.loginService = loginService;
        this.whatsAppLogin = whatsAppLogin;
    }

    @PostMapping("/otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    OtpSentResponse requestOtp(@Valid @RequestBody OtpRequest request) {
        OtpSentView sent = loginService.requestOtp(new RequestOtpCommand(request.phone()));
        return new OtpSentResponse(sent.sentTo(), sent.expiresInSeconds(), sent.resendAfterSeconds());
    }

    @PostMapping("/verify")
    SessionResponse verify(@Valid @RequestBody VerifyRequest request) {
        SessionView session = loginService.verify(new VerifyOtpCommand(request.phone(), request.code()));
        return new SessionResponse(session.token(), session.expiresAt(), UserResponse.from(session.user()));
    }

    /** The address is the caller's own (real behind Nginx, as in the public feed); it only limits how many requests wait. */
    @PostMapping("/whatsapp")
    @ResponseStatus(HttpStatus.CREATED)
    WhatsAppStartedResponse startWhatsApp(@Valid @RequestBody WhatsAppStartRequest request, HttpServletRequest http) {
        WhatsAppLoginStartedView started = whatsAppLogin.start(
                new StartWhatsAppLoginCommand(request.language(), http.getRemoteAddr()));
        return new WhatsAppStartedResponse(started.requestId(), started.code(), started.expiresInSeconds(),
                started.link());
    }

    /** Poll until LOGGED_IN (once) or EXPIRED; an unknown id is EXPIRED. The id travels in the body so no access log sees it. */
    @PostMapping("/whatsapp/status")
    WhatsAppStatusResponse collectWhatsApp(@Valid @RequestBody WhatsAppStatusRequest request) {
        WhatsAppLoginStatusView status = whatsAppLogin.collect(request.requestId());
        SessionView session = status.session();
        return new WhatsAppStatusResponse(status.status(), session == null ? null
                : new SessionResponse(session.token(), session.expiresAt(), UserResponse.from(session.user())));
    }

    record WhatsAppStartRequest(@NotBlank @Pattern(regexp = "en|hi|mr") String language) {
    }

    record WhatsAppStatusRequest(@NotBlank @Size(max = 100) String requestId) {
    }

    record WhatsAppStartedResponse(String requestId, String code, long expiresInSeconds, String link) {
    }

    record WhatsAppStatusResponse(String status, SessionResponse session) {
    }

    record OtpRequest(@NotBlank @Size(max = 20) String phone) {
    }

    record VerifyRequest(@NotBlank @Size(max = 20) String phone, @NotBlank @Pattern(regexp = "\\d{6}") String code) {
    }

    record OtpSentResponse(String sentTo, long expiresInSeconds, long resendAfterSeconds) {
    }

    /** Send {@code token} as "Authorization: Bearer ..." on every request. */
    record SessionResponse(String token, Instant expiresAt, UserResponse user) {
    }
}
