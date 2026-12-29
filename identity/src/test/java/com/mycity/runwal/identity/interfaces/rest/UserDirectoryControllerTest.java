package com.mycity.runwal.identity.interfaces.rest;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.identity.application.query.StaffTowersView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.UserNamesQuery;
import com.mycity.runwal.identity.application.query.UsersWithRoleQuery;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserDirectoryController.class)
class UserDirectoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDirectoryService directory;

    @Test
    void namesForIds() throws Exception {
        given(directory.names(new UserNamesQuery(1, List.of(4L, 3L))))
                .willReturn(List.of(new UserNameView(4, "Meera", null, null, false, false), new UserNameView(3, "Suresh", null, null, false, false)));

        mockMvc.perform(get("/identity/societies/1/users").param("ids", "4,3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Meera"))
                .andExpect(jsonPath("$[0].phone").doesNotExist());
    }

    @Test
    void staffList() throws Exception {
        given(directory.withRole(new UsersWithRoleQuery(1, "STAFF", null))).willReturn(List.of(new UserNameView(3, "Suresh", null, null, false, false)));

        mockMvc.perform(get("/identity/societies/1/users").param("role", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3));
    }

    @Test
    void residentsByName() throws Exception {
        given(directory.withRole(new UsersWithRoleQuery(1, "RESIDENT", "mee")))
                .willReturn(List.of(new UserNameView(4, "Meera", null, null, false, false)));

        mockMvc.perform(get("/identity/societies/1/users").param("role", "RESIDENT").param("name", "mee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(4));
    }

    @Test
    void staffAndTheirTowers() throws Exception {
        given(directory.staffTowers(new SocietyId(1))).willReturn(List.of(
                new StaffTowersView(new UserNameView(3, "Suresh", null, "PLUMBER", false, false), List.of(3L, 7L))));

        mockMvc.perform(get("/identity/societies/1/users/staff-towers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].user.name").value("Suresh"))
                .andExpect(jsonPath("$[0].towerIds[1]").value(7));
    }

    @Test
    void needsExactlyOneOfIdsOrRole() throws Exception {
        mockMvc.perform(get("/identity/societies/1/users")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/identity/societies/1/users").param("ids", "1").param("role", "STAFF"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(directory);
    }
}
