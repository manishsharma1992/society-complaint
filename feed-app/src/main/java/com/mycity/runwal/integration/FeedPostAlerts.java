package com.mycity.runwal.integration;

import com.mycity.runwal.feed.domain.event.PostSubmitted;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * A submitted post alerts the moderators on WhatsApp, so it does not wait unseen. The alert carries neither the
 * author nor the text. Runs after the submission is committed, on another thread, so WhatsApp being slow or down
 * never slows or undoes a submission.
 */
@Component
class FeedPostAlerts {

    private final NotificationService notifications;

    FeedPostAlerts(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(PostSubmitted event) {
        notifications.alert(NoticeKind.FEED_POST_WAITING);
    }
}
