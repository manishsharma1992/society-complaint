package com.mycity.runwal.complaint.domain.model.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

    @Test
    void spacesAroundItAreDropped() {
        assertThat(new EmailAddress(" b2.committee+reports@example.org ").value()).isEqualTo("b2.committee+reports@example.org");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "tower", "tower@", "@example.org", "tower@example", "tower@example.", "a@b@example.org",
            "one@example.org,two@example.org", "one@example.org two@example.org", "Tower <tower@example.org>",
            "tower@example.org\nBcc: other@example.org"})
    void anythingButOneAddressIsRefusedWithoutRepeatingIt(String wrong) {
        assertThatThrownBy(() -> new EmailAddress(wrong)).isInstanceOf(InvalidComplaintException.class)
                .hasMessageNotContaining("@");
    }

    @Test
    void anAddressLongerThanMailAllowsIsRefused() {
        assertThatThrownBy(() -> new EmailAddress("a".repeat(250) + "@example.org"))
                .isInstanceOf(InvalidComplaintException.class);
    }
}
