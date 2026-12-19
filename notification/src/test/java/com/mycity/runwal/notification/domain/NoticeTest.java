package com.mycity.runwal.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoticeTest {

    @Test
    void whitespaceIsCollapsedBecauseWhatsAppRefusesNewlinesTabsAndLongSpaces() {
        Notice notice = new Notice(NoticeKind.COMPLAINT_RESOLVED, 42, List.of("  Leaking\n\ttap     in B2 "));

        assertThat(notice.params()).containsExactly("Leaking tap in B2");
    }

    @Test
    void anEmptyValueBecomesADashBecauseWhatsAppRefusesEmptyOnes() {
        Notice notice = new Notice(NoticeKind.COMPLAINT_ASSIGNED, 42, List.of("Leak", "  "));

        assertThat(notice.params()).containsExactly("Leak", "-");
    }

    @Test
    void eachKindNamesItsTemplate() {
        assertThat(NoticeKind.COMPLAINT_ASSIGNED.template()).isEqualTo("complaint_assigned_v2");
        assertThat(NoticeKind.COMPLAINT_HANDED_TO_YOU.template()).isEqualTo("complaint_handed_to_you_v2");
        assertThat(NoticeKind.COMPLAINT_COMMENT.template()).isEqualTo("complaint_comment_v2");
        assertThat(NoticeKind.FEED_POST_WAITING.template()).isEqualTo("feed_post_waiting");
    }
}
