package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.application.command.StartWhatsAppLoginCommand;
import com.mycity.runwal.identity.application.port.AccessTokenIssuer;
import com.mycity.runwal.identity.application.port.LoginCodeSource;
import com.mycity.runwal.identity.application.query.SessionView;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStartedView;
import com.mycity.runwal.identity.application.query.WhatsAppLoginStatusView;
import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.AppUserRepository;
import com.mycity.runwal.identity.domain.model.user.Language;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLogin;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLoginRepository;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login by sending a code on WhatsApp: the browser asks for a code, the person sends it from their phone, the
 * WhatsApp webhook calls {@link #confirm}, and the browser collects its session once.
 */
@ApplicationService
public class WhatsAppLoginService {

    // Shorter than a code login (30 days): a phished "send this code" login cannot be revoked.
    static final Duration WHATSAPP_SESSION_VALIDITY = Duration.ofDays(7);
    static final int MAX_PENDING_PER_ADDRESS = 3;
    static final int MAX_PENDING = 500;

    private final WhatsAppLoginRepository logins;
    private final AppUserRepository users;
    private final LoginCodeSource codeSource;
    private final AccessTokenIssuer tokenIssuer;
    private final Clock clock;
    private final WhatsAppLoginSettings settings;

    public WhatsAppLoginService(WhatsAppLoginRepository logins, AppUserRepository users, LoginCodeSource codeSource,
                                AccessTokenIssuer tokenIssuer, Clock clock, WhatsAppLoginSettings settings) {
        this.logins = logins;
        this.users = users;
        this.codeSource = codeSource;
        this.tokenIssuer = tokenIssuer;
        this.clock = clock;
        this.settings = settings;
    }

    public synchronized WhatsAppLoginStartedView start(StartWhatsAppLoginCommand command) {
        if (!settings.enabled()) {
            throw new WhatsAppLoginUnavailableException();
        }
        Language language = Language.from(command.language());
        Instant now = clock.instant();
        logins.removeExpired(now);
        if (logins.count() >= MAX_PENDING || logins.countFrom(limitKey(command.address())) >= MAX_PENDING_PER_ADDRESS) {
            throw new TooManyCodesException("Too many login requests; try again in a few minutes");
        }
        LoginCode code = codeSource.newCode();
        while (logins.findByCode(code).isPresent()) {
            code = codeSource.newCode();
        }
        WhatsAppLogin login = WhatsAppLogin.request(codeSource.newRequestId(), code, language, limitKey(command.address()), now);
        logins.save(login);
        String message = "Log me in to " + settings.site() + ": " + login.code().display();
        String link = "https://wa.me/" + settings.number() + "?text="
                + URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
        return new WhatsAppLoginStartedView(login.requestId(), login.code().display(), WhatsAppLogin.VALIDITY.toSeconds(),
                link);
    }

    /** IPv4 as is; IPv6 by its /64 prefix, since one client owns all 2^64 addresses in it. */
    private static String limitKey(String address) {
        if (address == null || !address.contains(":")) {
            return address;
        }
        try {
            byte[] bytes = java.net.InetAddress.getByName(address).getAddress();
            return bytes.length == 16 ? java.util.HexFormat.of().formatHex(bytes, 0, 8) : address;
        } catch (java.net.UnknownHostException e) {
            return address;
        }
    }

    /** The reply to send to {@code fromDigits}, if any; messages without a code get none. */
    @Transactional
    public synchronized Optional<String> confirm(String fromDigits, String text) {
        List<LoginCode> codes = LoginCode.findAllIn(text);
        if (codes.isEmpty()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        logins.removeExpired(now);
        PhoneNumber phone;
        try {
            phone = PhoneNumber.parse("+" + fromDigits);
        } catch (InvalidIdentityException e) {
            return Optional.of(Replies.notIndian(settings.site()));
        }
        Optional<WhatsAppLogin> pending = codes.stream().map(logins::findByCode).flatMap(Optional::stream)
                .filter(login -> login.isPending(now)).findFirst();
        if (pending.isEmpty()) {
            return Optional.of(Replies.expired(settings.site()));
        }
        WhatsAppLogin login = pending.get();
        if (users.findByPhone(phone).isEmpty()) {
            users.save(AppUser.verified(users.nextId(), phone, now));
        }
        login.confirm(phone, now);
        logins.save(login);
        return Optional.of(Replies.confirmed(login.language(), settings.site()));
    }

    /** Hands the session to the browser that asked, once; anything unknown or used up is EXPIRED. */
    // Read-only: it writes nothing to the database, but the stored user's roles load lazily, so the lookup and the
    // session must happen inside a transaction (without one, collecting a confirmed login fails).
    @Transactional(readOnly = true)
    public synchronized WhatsAppLoginStatusView collect(String requestId) {
        Instant now = clock.instant();
        logins.removeExpired(now);
        Optional<WhatsAppLogin> found = logins.findByRequestId(requestId);
        if (found.isEmpty()) {
            return new WhatsAppLoginStatusView("EXPIRED", null);
        }
        WhatsAppLogin login = found.get();
        if (login.confirmedBy().isEmpty()) {
            return new WhatsAppLoginStatusView("PENDING", null);
        }
        // The user row may not be committed yet (confirm commits after it returns): stay PENDING, lose nothing.
        Optional<AppUser> owner = users.findByPhone(login.confirmedBy().get());
        if (owner.isEmpty()) {
            return new WhatsAppLoginStatusView("PENDING", null);
        }
        AppUser user = owner.get();
        Instant expiresAt = now.plus(WHATSAPP_SESSION_VALIDITY);
        SessionView session = new SessionView(tokenIssuer.issue(user, now, expiresAt), expiresAt, UserView.of(user));
        logins.remove(login);
        return new WhatsAppLoginStatusView("LOGGED_IN", session);
    }

    /** Hindi and Marathi texts are plain translations awaiting review by native speakers. */
    private static final class Replies {

        static String confirmed(Language language, String site) {
            return switch (language) {
                case EN -> "You're logged in to " + site + " on the device that showed this code. "
                        + "If that wasn't you, ignore this message and tell the moderators.";
                case HI -> "आप " + site + " पर उस डिवाइस में लॉग इन हो गए हैं जिस पर यह कोड दिखा था। "
                        + "अगर यह आप नहीं थे, तो इस संदेश को अनदेखा करें और मॉडरेटरों को बताएं।";
                case MR -> "तुम्ही " + site + " वर ज्या डिव्हाइसवर हा कोड दिसला होता त्यावर लॉग इन झाला आहात. "
                        + "हे तुम्ही नसाल, तर हा संदेश दुर्लक्षित करा आणि मॉडरेटरना सांगा.";
            };
        }

        static String expired(String site) {
            return "That login code has expired or was already used. Tap \"Log in with WhatsApp\" again on " + site + ".";
        }

        static String notIndian(String site) {
            return "Only Indian mobile numbers can log in to " + site + ".";
        }
    }
}
