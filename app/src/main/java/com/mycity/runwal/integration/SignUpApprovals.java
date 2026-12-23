package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.command.ApproveFromPhoneCommand;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.query.WaitingSignUpQuery;
import com.mycity.runwal.identity.application.service.FlatFullException;
import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.domain.model.notice.Reply;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import com.mycity.runwal.residency.application.query.GetFlatQuery;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Notification's IncomingMessages port on Seva: the buttons under a sign-up message ({@link SignUpAlerts}). Approve
 * only asks; Yes approves. Each tap is checked against who the sender is right now; anyone else gets no answer.
 * Texts that people type are not answered.
 */
@Component
class SignUpApprovals implements IncomingMessages {

    private final RegistrationService registrations;
    private final ResidencyQueryService residency;

    SignUpApprovals(RegistrationService registrations, ResidencyQueryService residency) {
        this.registrations = registrations;
        this.residency = residency;
    }

    @Override
    public Optional<String> replyTo(String fromDigits, String text) {
        return Optional.empty();
    }

    @Override
    public Optional<Reply> replyToTap(String fromDigits, String value) {
        return SignUpButton.parse(value).flatMap(button ->
                registrations.reviewer(fromDigits, new SocietyId(button.societyId()))
                        .map(reviewer -> answer(fromDigits, button, Texts.in(reviewer.language()))));
    }

    private Reply answer(String fromDigits, SignUpButton button, Texts texts) {
        if (button.staff()) {
            // the reviewer picks the towers staff work in, which a button cannot ask
            return registrations.waiting(new WaitingSignUpQuery(button.societyId(), button.userId(), null))
                    .map(signUp -> new Reply(texts.staffInApp.formatted(signUp.name()), List.of()))
                    .orElse(new Reply(texts.noLongerWaiting, List.of()));
        }
        Optional<UserView> signUp;
        try {
            signUp = signUpFor(fromDigits, button);
        } catch (FlatFullException e) {
            return new Reply(texts.flatFull.formatted(flat(button)), List.of());
        }
        if (signUp.isEmpty()) {
            return new Reply(texts.noLongerWaiting, List.of());
        }
        String name = signUp.get().name();
        return switch (button.step()) {
            case ASK -> new Reply(texts.ask.formatted(name, flat(button)), List.of(
                    new ReplyButton(button.with(SignUpButton.Step.YES).value(), texts.yes),
                    new ReplyButton(button.with(SignUpButton.Step.NO).value(), texts.cancel)));
            case YES -> new Reply(texts.approved.formatted(name), List.of());
            case NO -> new Reply(texts.notApproved, List.of());
        };
    }

    private Optional<UserView> signUpFor(String fromDigits, SignUpButton button) {
        return button.step() == SignUpButton.Step.YES
                ? registrations.approveFromPhone(new ApproveFromPhoneCommand(fromDigits, button.societyId(),
                        button.userId(), button.flatId()))
                : registrations.waiting(new WaitingSignUpQuery(button.societyId(), button.userId(), button.flatId()));
    }

    private String flat(SignUpButton button) {
        return residency.flatLabel(new GetFlatQuery(button.societyId(), button.flatId())).orElse("-");
    }

    private enum Texts {
        EN("Approve %s for flat %s?", "Yes, approve", "Cancel", "Approved. %s can now use Seva.",
                "Not approved. The sign-up is still waiting.", "This sign-up is no longer waiting.",
                "Not approved: flat %s already has two residents.",
                "%s signed up as staff. Choose the towers they work in: tap Open in app, or in Seva go to Profile,"
                        + " Manage, Sign-ups."),
        HI("%s को फ़्लैट %s के लिए मंज़ूर करें?", "हाँ, मंज़ूर करें", "रद्द करें",
                "मंज़ूर हो गया। %s अब Seva इस्तेमाल कर सकते हैं।",
                "मंज़ूर नहीं किया गया। पंजीकरण अब भी इंतज़ार में है।", "यह पंजीकरण अब इंतज़ार में नहीं है।",
                "मंज़ूर नहीं हुआ: फ़्लैट %s में पहले से दो निवासी पंजीकृत हैं।",
                "%s ने स्टाफ़ के रूप में पंजीकरण किया है। वे किन टावरों में काम करते हैं, यह चुनें: ऐप में खोलें दबाएँ,"
                        + " या Seva में प्रोफ़ाइल, प्रबंधन, पंजीकरण पर जाएँ।"),
        MR("%s यांना फ्लॅट %s साठी मंजूर करायचे?", "होय, मंजूर करा", "रद्द करा",
                "मंजूर झाले. %s आता Seva वापरू शकतात.",
                "मंजूर केले नाही. नोंदणी अजून प्रतीक्षेत आहे.", "ही नोंदणी आता प्रतीक्षेत नाही.",
                "मंजूर झाले नाही: फ्लॅट %s मध्ये आधीच दोन रहिवासी नोंदणीकृत आहेत.",
                "%s यांनी कर्मचारी म्हणून नोंदणी केली आहे. ते कोणत्या टॉवरमध्ये काम करतात ते निवडा: ॲपमध्ये उघडा दाबा,"
                        + " किंवा Seva मध्ये प्रोफाइल, व्यवस्थापन, नोंदणी येथे जा.");

        private final String ask;
        private final String yes;
        private final String cancel;
        private final String approved;
        private final String notApproved;
        private final String noLongerWaiting;
        private final String flatFull;
        private final String staffInApp;

        Texts(String ask, String yes, String cancel, String approved, String notApproved, String noLongerWaiting,
              String flatFull, String staffInApp) {
            this.ask = ask;
            this.yes = yes;
            this.cancel = cancel;
            this.approved = approved;
            this.notApproved = notApproved;
            this.noLongerWaiting = noLongerWaiting;
            this.flatFull = flatFull;
            this.staffInApp = staffInApp;
        }

        static Texts in(String language) {
            return switch (language) {
                case "hi" -> HI;
                case "mr" -> MR;
                default -> EN;
            };
        }
    }
}
