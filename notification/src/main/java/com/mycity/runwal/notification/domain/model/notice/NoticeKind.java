package com.mycity.runwal.notification.domain.model.notice;

import java.util.Locale;

/** What happened to a complaint; each kind is one WhatsApp template approved by Meta (in en, hi and mr). */
public enum NoticeKind {
    /** To the resident: params title, assigned staff member's name. */
    COMPLAINT_ASSIGNED,
    /** To the assignee: param title. */
    JOB_ASSIGNED,
    /** To the resident: param title. */
    COMPLAINT_WORK_STARTED,
    /** To the resident, asking them to check and close: param title. */
    COMPLAINT_RESOLVED,
    /** To the resident: params title, reason. */
    COMPLAINT_REJECTED,
    /** To the other side of the conversation, without the comment's text: param title. */
    COMPLAINT_COMMENT;

    /** The template's name in WhatsApp Manager, e.g. "complaint_resolved". */
    public String template() {
        return name().toLowerCase(Locale.ROOT);
    }
}
