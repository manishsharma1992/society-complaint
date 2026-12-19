package com.mycity.runwal.notification.domain.model.notice;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.List;
import java.util.Objects;

/**
 * One message about a complaint: the template, its body values and the complaint it links to.
 * WhatsApp refuses values with newlines, tabs or long runs of spaces, so each value is folded onto one line; it
 * refuses empty values too (e.g. a staff member who never gave a name), so those become "-".
 */
@ValueObject
public record Notice(NoticeKind kind, long complaintId, List<String> params) {

    public Notice {
        Objects.requireNonNull(kind, "kind");
        params = params.stream().map(Notice::onOneLine).toList();
    }

    /** The value as WhatsApp accepts it in a template. */
    public static String onOneLine(String value) {
        String folded = value.strip().replaceAll("\\s+", " ");
        return folded.isEmpty() ? "-" : folded;
    }
}
