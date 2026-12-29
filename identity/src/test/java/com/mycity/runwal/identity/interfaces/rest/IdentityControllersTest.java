package com.mycity.runwal.identity.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.StaffTowersView;
import com.mycity.runwal.identity.application.command.SetStaffTowersCommand;
import com.mycity.runwal.identity.application.command.ApproveRegistrationCommand;
import com.mycity.runwal.identity.application.command.GrantRoleCommand;
import com.mycity.runwal.identity.application.command.RegisterCommand;
import com.mycity.runwal.identity.application.command.SetWhatsAppUpdatesCommand;
import com.mycity.runwal.identity.application.command.RequestOtpCommand;
import com.mycity.runwal.identity.application.command.RevokeRoleCommand;
import com.mycity.runwal.identity.application.command.StartWhatsAppLoginCommand;
import com.mycity.runwal.identity.application.command.VerifyOtpCommand;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStartedView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStatusView;
import com.mycity.runwal.identity.application.service.WhatsAppLoginService;
import com.mycity.runwal.identity.application.service.WhatsAppLoginUnavailableException;
import com.mycity.runwal.identity.application.query.FlatClaimView;
import com.mycity.runwal.identity.application.query.ListPendingRegistrationsQuery;
import com.mycity.runwal.identity.application.query.OtpSentView;
import com.mycity.runwal.identity.application.query.RoleView;
import com.mycity.runwal.identity.application.query.SessionView;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.service.ActionNotAllowedException;
import com.mycity.runwal.identity.application.service.LoginFailedException;
import com.mycity.runwal.identity.application.service.OtpLoginService;
import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.identity.application.service.RoleService;
import com.mycity.runwal.identity.application.service.SessionService;
import com.mycity.runwal.identity.application.service.TooManyCodesException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({LoginController.class, MeController.class, StaffTowersController.class, RegistrationController.class, UserRoleController.class})
class IdentityControllersTest {

    private static final UserView PENDING = new UserView(100, "+919876543210", "Manish Sharma", "PENDING", List.of(),
            new FlatClaimView(1, 667L, "OWNER"), null, false, false, "en");
    private static final UserView ACTIVE = new UserView(100, "+919876543210", "Manish Sharma", "ACTIVE",
            List.of(new RoleView("RESIDENT", 1, null)), new FlatClaimView(1, 667L, "OWNER"), null, false, false, "en");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OtpLoginService loginService;

    @MockitoBean
    private WhatsAppLoginService whatsAppLoginService;
    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private RoleService roleService;

    @MockitoBean
    private SessionService sessionService;

    @Test
    void requestAndVerifyCode() throws Exception {
        given(loginService.requestOtp(new RequestOtpCommand("98765 43210")))
                .willReturn(new OtpSentView("+91******3210", 300, 30));
        given(loginService.verify(new VerifyOtpCommand("98765 43210", "123456")))
                .willReturn(new SessionView("jwt", Instant.parse("2026-11-24T08:00:00Z"), ACTIVE));

        mockMvc.perform(post("/identity/login/otp").contentType(MediaType.APPLICATION_JSON).content("""
                        {"phone": "98765 43210"}"""))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.sentTo").value("+91******3210"))
                .andExpect(jsonPath("$.resendAfterSeconds").value(30));
        mockMvc.perform(post("/identity/login/verify").contentType(MediaType.APPLICATION_JSON).content("""
                        {"phone": "98765 43210", "code": "123456"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt"))
                .andExpect(jsonPath("$.user.status").value("ACTIVE"))
                .andExpect(jsonPath("$.user.roles[0].role").value("RESIDENT"));
    }

    @Test
    void wrongCodeIs401AndTooManyCodesIs429() throws Exception {
        given(loginService.verify(any())).willThrow(new LoginFailedException());
        given(loginService.requestOtp(any())).willThrow(new TooManyCodesException("Please wait 20 seconds"));

        mockMvc.perform(post("/identity/login/verify").contentType(MediaType.APPLICATION_JSON).content("""
                        {"phone": "98765 43210", "code": "000000"}"""))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/identity/login/otp").contentType(MediaType.APPLICATION_JSON).content("""
                        {"phone": "98765 43210"}"""))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Please wait 20 seconds"));
    }

    @Test
    void codeMustBeSixDigits() throws Exception {
        mockMvc.perform(post("/identity/login/verify").contentType(MediaType.APPLICATION_JSON).content("""
                        {"phone": "98765 43210", "code": "12ab"}"""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(loginService);
    }

    @Test
    void meAndSelfSignUp() throws Exception {
        given(registrationService.me()).willReturn(Optional.of(PENDING));
        given(registrationService.register(new RegisterCommand("Manish Sharma", 1, 667L, "OWNER")))
                .willReturn(Optional.of(PENDING));

        mockMvc.perform(get("/identity/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(post("/identity/me/registration").contentType(MediaType.APPLICATION_JSON).content("""
                                {"name": "Manish Sharma", "societyId": 1, "flatId": 667, "occupancy": "OWNER"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.flatId").value(667));
        given(registrationService.register(new RegisterCommand("Ramesh Patil", 1, null, "STAFF")))
                .willReturn(Optional.of(PENDING));
        mockMvc.perform(post("/identity/me/registration").contentType(MediaType.APPLICATION_JSON).content("""
                                {"name": "Ramesh Patil", "societyId": 1, "occupancy": "STAFF"}"""))
                .andExpect(status().isOk());
    }

    @Test
    void turnWhatsAppUpdatesOn() throws Exception {
        UserView on = new UserView(100, "+919876543210", "Manish Sharma", "ACTIVE", List.of(), null, null, false,
                true, "mr");
        given(registrationService.setWhatsAppUpdates(new SetWhatsAppUpdatesCommand(true, "mr")))
                .willReturn(Optional.of(on));

        mockMvc.perform(put("/identity/me/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"on": true, "language": "mr"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.whatsappUpdates").value(true))
                .andExpect(jsonPath("$.language").value("mr"));
        mockMvc.perform(put("/identity/me/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"on": true, "language": "fr"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void renewSessionAfterApproval() throws Exception {
        given(sessionService.renew()).willReturn(Optional.of(new SessionView("jwt2", Instant.parse("2026-11-24T08:00:00Z"), ACTIVE)));

        mockMvc.perform(post("/identity/me/session"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt2"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-24T08:00:00Z"))
                .andExpect(jsonPath("$.user.status").value("ACTIVE"));
    }

    @Test
    void reviewRegistrations() throws Exception {
        given(registrationService.pending(new ListPendingRegistrationsQuery(1))).willReturn(List.of(PENDING));
        given(registrationService.approve(new ApproveRegistrationCommand(1, 100, null))).willReturn(Optional.of(ACTIVE));
        given(registrationService.approve(new ApproveRegistrationCommand(1, 404, null))).willReturn(Optional.empty());

        mockMvc.perform(get("/identity/societies/1/registrations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Manish Sharma"));
        mockMvc.perform(post("/identity/societies/1/registrations/100/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(post("/identity/societies/1/registrations/100/approve").contentType(MediaType.APPLICATION_JSON)
                        .content("{}")) // what the web app sends for a resident
                .andExpect(status().isOk());
        mockMvc.perform(post("/identity/societies/1/registrations/404/approve"))
                .andExpect(status().isNotFound());
        given(registrationService.approve(new ApproveRegistrationCommand(1, 101, List.of(3L, 4L))))
                .willReturn(Optional.of(ACTIVE));
        mockMvc.perform(post("/identity/societies/1/registrations/101/approve").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"towerIds": [3, 4]}"""))
                .andExpect(status().isOk());
        mockMvc.perform(post("/identity/societies/1/registrations/101/approve").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"towerIds": [0]}"""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/identity/societies/1/registrations/100/reject").contentType(MediaType.APPLICATION_JSON).content("""
                                {"reason": " "}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notAllowedIs403() throws Exception {
        given(registrationService.pending(new ListPendingRegistrationsQuery(1)))
                .willThrow(new ActionNotAllowedException("Only the society admin can see pending registrations"));

        mockMvc.perform(get("/identity/societies/1/registrations"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Not allowed"));
    }

    @Test
    void grantAndRevokeRoles() throws Exception {
        given(roleService.grant(new GrantRoleCommand(1, 100, "TOWER_ADMIN", 7L))).willReturn(Optional.of(ACTIVE));
        given(roleService.revoke(new RevokeRoleCommand(1, 100, "TOWER_ADMIN", 7L))).willReturn(Optional.of(ACTIVE));

        mockMvc.perform(post("/identity/societies/1/users/100/roles").contentType(MediaType.APPLICATION_JSON).content("""
                                {"role": "TOWER_ADMIN", "towerId": 7}"""))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/identity/societies/1/users/100/roles").param("role", "TOWER_ADMIN").param("towerId", "7"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/identity/societies/1/users/100/roles").contentType(MediaType.APPLICATION_JSON).content("""
                                {"role": "GUARD"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startingAWhatsAppLogin() throws Exception {
        given(whatsAppLoginService.start(new StartWhatsAppLoginCommand("hi", "127.0.0.1")))
                .willReturn(new WhatsAppLoginStartedView("req-1", "K7P2-9XQM", 300, "https://wa.me/919000000009?text=x"));
        mockMvc.perform(post("/identity/login/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"language": "hi"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestId").value("req-1"))
                .andExpect(jsonPath("$.code").value("K7P2-9XQM"))
                .andExpect(jsonPath("$.expiresInSeconds").value(300))
                .andExpect(jsonPath("$.link").value("https://wa.me/919000000009?text=x"));
        mockMvc.perform(post("/identity/login/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"language": "fr"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void collectingAPendingLogin() throws Exception {
        given(whatsAppLoginService.collect("req-1")).willReturn(new WhatsAppLoginStatusView("PENDING", null));
        given(whatsAppLoginService.collect("req-2")).willReturn(new WhatsAppLoginStatusView("LOGGED_IN",
                new SessionView("jwt", Instant.parse("2026-12-05T08:00:00Z"), ACTIVE)));
        mockMvc.perform(post("/identity/login/whatsapp/status").contentType(MediaType.APPLICATION_JSON).content("""
                                {"requestId": "req-1"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.session").doesNotExist());
        mockMvc.perform(post("/identity/login/whatsapp/status").contentType(MediaType.APPLICATION_JSON).content("""
                                {"requestId": "req-2"}"""))
                .andExpect(jsonPath("$.status").value("LOGGED_IN"))
                .andExpect(jsonPath("$.session.token").value("jwt"))
                .andExpect(jsonPath("$.session.user.status").value("ACTIVE"));
        mockMvc.perform(post("/identity/login/whatsapp/status").contentType(MediaType.APPLICATION_JSON).content("""
                                {"requestId": " "}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void whatsAppLoginOffAnswers503() throws Exception {
        given(whatsAppLoginService.start(new StartWhatsAppLoginCommand("en", "127.0.0.1")))
                .willThrow(new WhatsAppLoginUnavailableException());
        mockMvc.perform(post("/identity/login/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"language": "en"}"""))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void tooManyWhatsAppLoginsAnswers429() throws Exception {
        given(whatsAppLoginService.start(new StartWhatsAppLoginCommand("en", "127.0.0.1")))
                .willThrow(new TooManyCodesException("slow down"));
        mockMvc.perform(post("/identity/login/whatsapp").contentType(MediaType.APPLICATION_JSON).content("""
                                {"language": "en"}"""))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void staffTowersAreSetTogetherAndMustBeGiven() throws Exception {
        given(roleService.setStaffTowers(new SetStaffTowersCommand(1, 3, List.of(3L, 7L)))).willReturn(Optional.of(
                new StaffTowersView(new UserNameView(3, "Suresh", null, null, false, false), List.of(3L, 7L))));

        mockMvc.perform(put("/identity/societies/1/users/3/towers").contentType(MediaType.APPLICATION_JSON).content("""
                                {"towerIds": [3, 7]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.towerIds[0]").value(3));
        // a missing list must not be read as "all towers"
        mockMvc.perform(put("/identity/societies/1/users/3/towers").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
