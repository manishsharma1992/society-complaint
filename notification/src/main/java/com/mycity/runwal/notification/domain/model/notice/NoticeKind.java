package com.mycity.runwal.notification.domain.model.notice;

import java.util.Locale;

/** What someone is told; each kind is one WhatsApp template approved by Meta (complaint ones in en, hi and mr). */
public enum NoticeKind {
    /** To the resident: params title, assigned staff member's name. */
    COMPLAINT_ASSIGNED,
    /** To the assignee: param title. */
    COMPLAINT_HANDED_TO_YOU,
    /** To the resident: param title. */
    COMPLAINT_WORK_STARTED,
    /** To the resident, asking them to check and close: param title. */
    COMPLAINT_RESOLVED,
    /** To the resident: params title, reason. */
    COMPLAINT_REJECTED,
    /** To the other side of the conversation, without the comment's text: param title. */
    COMPLAINT_COMMENT,
    /** To the resident: params title, how long (in their language). */
    COMPLAINT_ON_HOLD,
    /** To the assignee, who has not said how long it will take: param title. */
    COMPLAINT_NEEDS_ESTIMATE,
    /** To the managers, while nobody is assigned: param title. */
    COMPLAINT_UNASSIGNED,
    /** To the feed's moderators, when a post waits for review: no params, no author, no text. */
    FEED_POST_WAITING;

    /**
     * The template's name in WhatsApp Manager, e.g. "complaint_resolved_v2". The complaint ones are _v2 because Meta
     * tied the first names to the Marketing category.
     */
    public String template() {
        String name = name().toLowerCase(Locale.ROOT);
        return this == FEED_POST_WAITING ? name : name + "_v2";
    }
}
