package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.ReportMailView;

/** Emails a tower its reports. */
public interface ReportMailer {

    /** Throws when the mail server does not take it. */
    void send(ReportMailView mail);
}
