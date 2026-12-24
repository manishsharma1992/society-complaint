package com.mycity.runwal.complaint.interfaces.rest;

import com.mycity.runwal.complaint.application.query.StaffPerformanceQuery;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.complaint.application.service.StaffReportService;
import com.mycity.runwal.complaint.application.service.StaffReportDocumentService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** How the maintenance staff performed in a period, for the screen and (admins) as a PDF. */
@RestController
@RequestMapping("/societies/{societyId}/reports/staff")
class StaffReportController {

    private final StaffReportService service;
    private final StaffReportDocumentService documents;

    StaffReportController(StaffReportService service, StaffReportDocumentService documents) {
        this.service = service;
        this.documents = documents;
    }

    @GetMapping
    List<StaffPerformanceResponse> report(@PathVariable long societyId, @RequestParam Instant from,
                                          @RequestParam Instant to, @RequestParam(required = false) Long towerId) {
        return service.report(new StaffPerformanceQuery(societyId, from, to, towerId)).stream()
                .map(StaffPerformanceResponse::of)
                .toList();
    }

    /** @param lang the web app's language: en, hi or mr */
    @GetMapping("/pdf")
    ResponseEntity<byte[]> pdf(@PathVariable long societyId, @RequestParam Instant from, @RequestParam Instant to,
                               @RequestParam(required = false) Long towerId, @RequestParam String lang) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(documents.create(new StaffPerformanceQuery(societyId, from, to, towerId), lang));
    }

    record StaffPerformanceResponse(long staffId, int assigned, int started, int resolved, int rejected,
                                    Long medianMinutesToStart, Long medianMinutesToResolve, int resolvedWithinSla,
                                    int openNow, int overdueNow, Double averageStars, int ratings) {
        static StaffPerformanceResponse of(StaffPerformanceView view) {
            return new StaffPerformanceResponse(view.staffId(), view.assigned(), view.started(), view.resolved(),
                    view.rejected(), view.medianMinutesToStart(), view.medianMinutesToResolve(),
                    view.resolvedWithinSla(), view.openNow(), view.overdueNow(),
                    view.averageStars(), view.ratings());
        }
    }
}
