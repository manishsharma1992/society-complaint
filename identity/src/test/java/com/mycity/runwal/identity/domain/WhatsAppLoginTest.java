package com.mycity.runwal.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.domain.model.user.Language;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLogin;
import java.security.SecureRandom;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class WhatsAppLoginTest {

    private static final Instant NOW = Instant.parse("2026-12-05T08:00:00Z");
    private static final PhoneNumber PHONE = PhoneNumber.parse("919000000001");

    private WhatsAppLogin login() {
        return WhatsAppLogin.request("req", new LoginCode("K7P29XQM"), Language.EN, "1.2.3.4", NOW);
    }

    @Test
    void aCodeConfirmsOnce() {
        WhatsAppLogin login = login();
        login.confirm(PHONE, NOW.plusSeconds(10));
        assertThat(login.confirmedBy()).contains(PHONE);
        assertThatThrownBy(() -> login.confirm(PHONE, NOW.plusSeconds(11))).isInstanceOf(InvalidIdentityException.class);
    }

    @Test
    void aCodeExpiresAfterFiveMinutes() {
        WhatsAppLogin login = login();
        assertThat(login.isPending(NOW.plusSeconds(299))).isTrue();
        assertThat(login.isExpired(NOW.plusSeconds(300))).isTrue();
        assertThatThrownBy(() -> login.confirm(PHONE, NOW.plusSeconds(300))).isInstanceOf(InvalidIdentityException.class);
    }

    @Test
    void codesAreFoundInsideOtherText() {
        assertThat(shown("hi, Log me in to x: k7p2 9xqm thanks")).containsExactly("K7P2-9XQM");
        assertThat(shown("Log me in to runwalltdfakepromises.com: K7P29XQM")).containsExactly("K7P2-9XQM");
        assertThat(LoginCode.findAllIn("hello")).isEmpty();
    }

    @Test
    void ordinaryWordsAreNotCodes() {
        assertThat(LoginCode.findAllIn("ok sent them")).isEmpty();
        assertThat(LoginCode.findAllIn("strength")).isEmpty();
    }

    @Test
    void aWordLikeTokenBeforeTheRealCodeDoesNotHideIt() {
        assertThat(shown("wxyz K7P2-9XQM")).contains("K7P2-9XQM");
        assertThat(shown("strength K7P2-9XQM")).contains("K7P2-9XQM");
    }

    private static java.util.List<String> shown(String text) {
        return LoginCode.findAllIn(text).stream().map(LoginCode::display).toList();
    }

    @Test
    void codesUseNoLookAlikes() {
        SecureRandom random = new SecureRandom();
        for (int i = 0; i < 200; i++) {
            assertThat(LoginCode.generate(random).value()).hasSize(8).doesNotContainPattern("[0O1IL]")
                    .containsPattern("[2-9]").containsPattern("[A-Z]");
        }
    }
}
