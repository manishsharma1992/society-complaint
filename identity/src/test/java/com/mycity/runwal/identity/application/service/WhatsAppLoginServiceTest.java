package com.mycity.runwal.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.identity.application.command.StartWhatsAppLoginCommand;
import com.mycity.runwal.identity.application.port.LoginCodeSource;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStartedView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStatusView;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLogin;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLoginRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WhatsAppLoginServiceTest {

    private static final Instant START = Instant.parse("2026-12-05T08:00:00Z");
    private static final String SITE = "runwalltdfakepromises.com";
    private static final String FROM = "919000000001";

    private final Map<String, WhatsAppLogin> stored = new LinkedHashMap<>();
    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final List<String> codes = new ArrayList<>(List.of("K7P29XQM"));
    private int issued;
    private int requests;
    private Instant now = START;
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };
    private final LoginCodeSource codeSource = new LoginCodeSource() {
        @Override
        public LoginCode newCode() {
            return new LoginCode(issued < codes.size() ? codes.get(issued++) : unique(issued++));
        }

        @Override
        public String newRequestId() {
            return "request-" + ++requests;
        }
    };
    private final WhatsAppLoginRepository repository = new WhatsAppLoginRepository() {
        @Override
        public void save(WhatsAppLogin login) {
            stored.put(login.requestId(), login);
        }

        @Override
        public Optional<WhatsAppLogin> findByRequestId(String requestId) {
            return Optional.ofNullable(stored.get(requestId));
        }

        @Override
        public Optional<WhatsAppLogin> findByCode(LoginCode code) {
            return stored.values().stream().filter(l -> l.code().equals(code)).findFirst();
        }

        @Override
        public void remove(WhatsAppLogin login) {
            stored.remove(login.requestId());
        }

        @Override
        public void removeExpired(Instant at) {
            stored.values().removeIf(l -> l.isExpired(at));
        }

        @Override
        public int count() {
            return stored.size();
        }

        @Override
        public int countFrom(String address) {
            return (int) stored.values().stream().filter(l -> l.address().equals(address)).count();
        }
    };
    private final WhatsAppLoginService service = serviceFor("919000000009");

    private WhatsAppLoginService serviceFor(String number) {
        return serviceFor(number, SITE);
    }

    private WhatsAppLoginService serviceFor(String number, String site) {
        return new WhatsAppLoginService(repository, users, codeSource,
                (user, issuedAt, expiresAt) -> "token-for-" + user.id().value() + "-" + user.status(), clock,
                new WhatsAppLoginSettings(number, site));
    }

    /** A different valid code for every n (n written in base 31). */
    private static String unique(int n) {
        String letters = LoginCode.ALPHABET;
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 8; i++, n /= letters.length()) {
            code.append(letters.charAt(n % letters.length()));
        }
        return code.toString();
    }

    private WhatsAppLoginStartedView start(String language, String address) {
        return service.start(new StartWhatsAppLoginCommand(language, address));
    }

    @Test
    void startGivesACodeAndAWhatsAppLink() {
        WhatsAppLoginStartedView started = start("en", "1.1.1.1");
        assertThat(started.code()).isEqualTo("K7P2-9XQM");
        assertThat(started.expiresInSeconds()).isEqualTo(300);
        assertThat(started.requestId()).isEqualTo("request-1");
        assertThat(started.link()).isEqualTo(
                "https://wa.me/919000000009?text=Log%20me%20in%20to%20runwalltdfakepromises.com%3A%20K7P2-9XQM");
    }

    @Test
    void withoutANumberWhatsAppLoginIsUnavailable() {
        assertThatThrownBy(() -> serviceFor("").start(new StartWhatsAppLoginCommand("en", "1.1.1.1")))
                .isInstanceOf(WhatsAppLoginUnavailableException.class);
    }

    @Test
    void withoutASiteWhatsAppLoginIsUnavailable() {
        assertThatThrownBy(() -> serviceFor("919000000009", " ").start(new StartWhatsAppLoginCommand("en", "1.1.1.1")))
                .isInstanceOf(WhatsAppLoginUnavailableException.class);
    }

    @Test
    void aCodeAlreadyPendingIsNotHandedOutAgain() {
        codes.add("K7P29XQM");
        codes.add("BBBBBBBB");
        start("en", "1.1.1.1");
        assertThat(start("en", "2.2.2.2").code()).isEqualTo("BBBB-BBBB");
    }

    @Test
    void aConfirmedLoginWhoseUserIsNotSavedYetStaysPending() {
        String id = start("en", "1.1.1.1").requestId();
        stored.get(id).confirm(PhoneNumber.parse(FROM), now);
        assertThat(service.collect(id).status()).isEqualTo("PENDING");
        assertThat(stored).containsKey(id);
        service.confirm(FROM, "no code here");
        users.save(AppUser.verified(users.nextId(), PhoneNumber.parse(FROM), now));
        assertThat(service.collect(id).status()).isEqualTo("LOGGED_IN");
        assertThat(stored).doesNotContainKey(id);
    }

    @Test
    void oneAddressGetsThreeAtATime() {
        for (int i = 0; i < 3; i++) {
            start("en", "1.1.1.1");
        }
        assertThatThrownBy(() -> start("en", "1.1.1.1")).isInstanceOf(TooManyCodesException.class);
        assertThat(start("en", "2.2.2.2").requestId()).isNotBlank();
    }

    @Test
    void oneIpv6PrefixGetsThreeAtATime() {
        start("en", "2001:db8:1:2:0:0:0:1");
        start("en", "2001:db8:1:2:aaaa:bbbb:cccc:dddd");
        start("en", "2001:db8:1:2::5");
        assertThatThrownBy(() -> start("en", "2001:db8:1:2:9:9:9:9")).isInstanceOf(TooManyCodesException.class);
        assertThat(start("en", "2001:db8:1:3::1").requestId()).isNotBlank();
    }

    @Test
    void anIpv4AddressIsCountedWhole() {
        for (int i = 0; i < 3; i++) {
            start("en", "1.1.1.1");
        }
        assertThat(start("en", "1.1.1.2").requestId()).isNotBlank();
    }

    @Test
    void aWordBeforeTheCodeStillConfirms() {
        start("en", "1.1.1.1");
        assertThat(service.confirm(FROM, "ok wxyz K7P2-9XQM thanks")).hasValueSatisfying(
                reply -> assertThat(reply).startsWith("You're logged in"));
    }

    @Test
    void ordinaryWordsGetNoReply() {
        assertThat(service.confirm(FROM, "ok sent them")).isEmpty();
        assertThat(service.confirm(FROM, "strength")).isEmpty();
    }

    @Test
    void collectingAnUnknownOrPendingRequestDoesNotTouchTheUsers() throws Exception {
        String id = start("en", "1.1.1.1").requestId();
        service.collect("nope");
        service.collect(id);
        assertThat(users.phoneLookups).isZero();
    }

    @Test
    void collectingReadsTheUserInsideAReadOnlyTransaction() throws Exception {
        // The stored user's roles load lazily: outside a transaction the lookup fails (LazyInitializationException)
        org.springframework.transaction.annotation.Transactional tx = WhatsAppLoginService.class
                .getMethod("collect", String.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isTrue();
    }

    @Test
    void noMoreThan500Pending() {
        for (int i = 0; i < 500; i++) {
            start("en", "10.0." + (i / 3) + ".1");
        }
        assertThatThrownBy(() -> start("en", "9.9.9.9")).isInstanceOf(TooManyCodesException.class);
    }

    @Test
    void expiredRequestsAreDroppedSoTheLimitFrees() {
        for (int i = 0; i < 3; i++) {
            start("en", "1.1.1.1");
        }
        now = START.plus(Duration.ofMinutes(6));
        assertThat(start("en", "1.1.1.1").requestId()).isNotBlank();
        assertThat(stored).hasSize(1);
    }

    @Test
    void pendingUntilConfirmed() {
        String id = start("en", "1.1.1.1").requestId();
        WhatsAppLoginStatusView status = service.collect(id);
        assertThat(status.status()).isEqualTo("PENDING");
        assertThat(status.session()).isNull();
    }

    @Test
    void aConfirmedLoginIsCollectedOnce() {
        String id = start("en", "1.1.1.1").requestId();
        assertThat(service.confirm(FROM, "Log me in to " + SITE + ": K7P2-9XQM")).hasValueSatisfying(
                reply -> assertThat(reply).startsWith("You're logged in to " + SITE));
        WhatsAppLoginStatusView status = service.collect(id);
        assertThat(status.status()).isEqualTo("LOGGED_IN");
        assertThat(status.session().token()).isEqualTo("token-for-100-VERIFIED");
        assertThat(status.session().user().phone()).isEqualTo("+919000000001");
        assertThat(status.session().expiresAt()).isEqualTo(START.plus(Duration.ofDays(7)));
        assertThat(service.collect(id).status()).isEqualTo("EXPIRED");
    }

    @Test
    void aNewNumberBecomesAVerifiedUser() {
        start("en", "1.1.1.1");
        service.confirm(FROM, "k7p2 9xqm");
        assertThat(users.findByPhone(PhoneNumber.parse(FROM))).hasValueSatisfying(
                user -> assertThat(user.status()).isEqualTo(UserStatus.VERIFIED));
    }

    @Test
    void anExistingUserIsReused() {
        start("en", "1.1.1.1");
        service.confirm(FROM, "K7P29XQM");
        String second = start("en", "1.1.1.1").code();
        service.confirm(FROM, second);
        assertThat(users.stored).hasSize(1);
    }

    @Test
    void theReplyIsInThePagesLanguage() {
        start("mr", "1.1.1.1");
        assertThat(service.confirm(FROM, "K7P2-9XQM")).hasValueSatisfying(
                reply -> assertThat(reply).contains(SITE).contains("तुम्ही"));
    }

    @Test
    void anUnknownCodeGetsTheExpiredReply() {
        assertThat(service.confirm(FROM, "ZZZ2-ZZZ3")).hasValueSatisfying(
                reply -> assertThat(reply).isEqualTo("That login code has expired or was already used. "
                        + "Tap \"Log in with WhatsApp\" again on " + SITE + "."));
    }

    @Test
    void aCodeWorksOnlyOnce() {
        start("en", "1.1.1.1");
        service.confirm(FROM, "K7P2-9XQM");
        assertThat(service.confirm("919000000002", "K7P2-9XQM")).hasValueSatisfying(
                reply -> assertThat(reply).startsWith("That login code has expired"));
    }

    @Test
    void anExpiredCodeGetsTheExpiredReply() {
        start("en", "1.1.1.1");
        now = START.plus(Duration.ofMinutes(5));
        assertThat(service.confirm(FROM, "K7P2-9XQM")).hasValueSatisfying(
                reply -> assertThat(reply).startsWith("That login code has expired"));
        assertThat(users.stored).isEmpty();
    }

    @Test
    void aMessageWithoutACodeGetsNoReply() {
        assertThat(service.confirm(FROM, "hello")).isEmpty();
    }

    @Test
    void aForeignNumberIsRefused() {
        String id = start("en", "1.1.1.1").requestId();
        assertThat(service.confirm("14155550100", "K7P2-9XQM")).hasValue(
                "Only Indian mobile numbers can log in to " + SITE + ".");
        assertThat(users.stored).isEmpty();
        assertThat(service.collect(id).status()).isEqualTo("PENDING");
    }

    @Test
    void anUnknownRequestIsExpired() {
        assertThat(service.collect("nope").status()).isEqualTo("EXPIRED");
    }
}
