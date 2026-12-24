package com.mycity.runwal.complaint.interfaces.rest;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.complaint.application.command.RateComplaintCommand;
import com.mycity.runwal.complaint.application.query.ComplaintRatingView;
import com.mycity.runwal.complaint.application.query.GetComplaintQuery;
import com.mycity.runwal.complaint.application.query.StaffRatingView;
import com.mycity.runwal.complaint.application.service.ActionNotAllowedException;
import com.mycity.runwal.complaint.application.service.ComplaintRatingService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ComplaintRatingController.class)
class ComplaintRatingControllerTest {

    private static final String RATING = "/complaint/societies/1/complaints/7/rating";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ComplaintRatingService service;

    @Test
    void ratesTheWork() throws Exception {
        given(service.rate(new RateComplaintCommand(1, 7, 4, "Neat"))).willReturn(Optional.of(
                new ComplaintRatingView(4, "Neat", Instant.parse("2026-12-20T06:00:00Z"), true)));

        mockMvc.perform(put(RATING).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stars\": 4, \"comment\": \"Neat\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stars").value(4))
                .andExpect(jsonPath("$.mayRate").value(true));
    }

    @Test
    void starsMustBeOneToFive() throws Exception {
        for (String body : List.of("{}", "{\"stars\": 0}", "{\"stars\": 6}")) {
            mockMvc.perform(put(RATING).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void aRatingIsRefusedToThoseItIsHiddenFrom() throws Exception {
        given(service.ratingOf(new GetComplaintQuery(1, 7))).willThrow(new ActionNotAllowedException("Hidden"));

        mockMvc.perform(get(RATING)).andExpect(status().isForbidden());
    }

    @Test
    void listsTheAverages() throws Exception {
        given(service.staffRatings(1)).willReturn(List.of(new StaffRatingView(30, 4.4, 5)));

        mockMvc.perform(get("/complaint/societies/1/staff-ratings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].staffId").value(30))
                .andExpect(jsonPath("$[0].averageStars").value(4.4))
                .andExpect(jsonPath("$[0].ratings").value(5));
    }
}
