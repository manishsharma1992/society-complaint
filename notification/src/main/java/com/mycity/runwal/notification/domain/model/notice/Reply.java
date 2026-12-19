package com.mycity.runwal.notification.domain.model.notice;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.List;
import java.util.Objects;

/** What we answer someone who tapped a button: a text, with up to three buttons or none. */
@ValueObject
public record Reply(String text, List<ReplyButton> buttons) {

    public Reply {
        Objects.requireNonNull(text, "text");
        buttons = List.copyOf(buttons);
    }
}
