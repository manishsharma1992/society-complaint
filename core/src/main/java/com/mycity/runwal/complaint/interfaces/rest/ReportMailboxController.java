package com.mycity.runwal.complaint.interfaces.rest;

import com.mycity.runwal.complaint.application.command.SetReportMailboxCommand;
import com.mycity.runwal.complaint.application.query.ListReportMailboxesQuery;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.application.service.ReportMailboxService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Where each tower's monthly report is emailed to; for the society admin only. */
@RestController
@RequestMapping("/societies/{societyId}/report-mailboxes")
class ReportMailboxController {

    private final ReportMailboxService service;

    ReportMailboxController(ReportMailboxService service) {
        this.service = service;
    }

    @GetMapping
    List<MailboxResponse> list(@PathVariable long societyId) {
        return responses(service.list(new ListReportMailboxesQuery(societyId)));
    }

    /** A blank address stops the tower's emails. */
    @PutMapping("/{towerId}")
    List<MailboxResponse> set(@PathVariable long societyId, @PathVariable long towerId,
                              @RequestBody MailboxRequest request) {
        return responses(service.set(new SetReportMailboxCommand(societyId, towerId, request.email())));
    }

    private static List<MailboxResponse> responses(List<ReportMailboxView> mailboxes) {
        return mailboxes.stream().map(m -> new MailboxResponse(m.towerId(), m.email())).toList();
    }

    record MailboxRequest(String email) {
    }

    record MailboxResponse(long towerId, String email) {
    }
}
