package com.mycity.runwal.complaint.interfaces.rest;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.complaint.application.command.SetReportMailboxCommand;
import com.mycity.runwal.complaint.application.query.ListReportMailboxesQuery;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.application.service.ActionNotAllowedException;
import com.mycity.runwal.complaint.application.service.ReportMailboxService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportMailboxController.class)
class ReportMailboxControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportMailboxService service;

    @Test
    void readAndSet() throws Exception {
        List<ReportMailboxView> b2 = List.of(new ReportMailboxView(1, 7, "tower@example.org"));
        given(service.list(new ListReportMailboxesQuery(1))).willReturn(b2);
        given(service.set(new SetReportMailboxCommand(1, 7, "tower@example.org"))).willReturn(b2);

        mockMvc.perform(get("/complaint/societies/1/report-mailboxes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].towerId").value(7))
                .andExpect(jsonPath("$[0].email").value("tower@example.org"));
        mockMvc.perform(put("/complaint/societies/1/report-mailboxes/7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"tower@example.org\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].towerId").value(7));
    }

    @Test
    void notTheSocietyAdminIs403() throws Exception {
        given(service.list(new ListReportMailboxesQuery(1))).willThrow(new ActionNotAllowedException("no"));

        mockMvc.perform(get("/complaint/societies/1/report-mailboxes")).andExpect(status().isForbidden());
    }
}
