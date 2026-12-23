# WhatsApp templates (Garden City Seva)

Submit these in WhatsApp Manager (business.facebook.com → WhatsApp Manager → Message templates), account
**Garden City Seva**. The app sends them by name and language code (`en`, `hi`, `mr`), so names and the order of
`{{n}}` values must match exactly. Hindi and Marathi texts: approved by a native speaker (2026-12-18).
The names end in `_v2` because the first versions were filed as Marketing, which Meta ties to the name. English also
has the footer "Turn these updates off any time in Profile." mr: "प्रोफाइलमध्ये जाऊन तुम्ही कधीही हे अपडेट्स बंद करू शकता." hi: प्रोफ़ाइल में जाकर कभी भी इन अपडेट्स को बंद कर दें।

No body may start or end with a `{{n}}` (Meta rejects it). Every complaint template: category **Utility**, one
**URL button** with a dynamic suffix:
`https://gardencityseva.com/complaints/{{1}}` (sample: `42`). In WhatsApp Manager type the URL without `{{1}}`: it adds it. Button text: en "Open complaint",
hi "शिकायत खोलें", mr "तक्रार उघडा". Body samples: `{{1}}` = "Leaking tap in the kitchen", `{{2}}` as noted.
hi "रसोई में टपकता नल" mr: "स्वयंपाकघरातील गळणारा नळ"
No promotional words: Meta moves such templates to Marketing (costlier) or suspends the number.

## complaint_assigned_v2 (to the resident): {{1}} title, {{2}} staff member's name (sample "Raju")
- en: Your complaint "{{1}}" is now with {{2}}. We'll message you again when work starts.
- hi: आपकी शिकायत "{{1}}" {{2}} देखेंगे। काम शुरू होते ही हम आपको फिर बताएँगे।
- mr: तुमची तक्रार "{{1}}" {{2}} पाहतील. काम सुरू झाले की आम्ही पुन्हा कळवू.

## complaint_handed_to_you_v2 (to the staff member or tower manager): {{1}} title
Says "complaint", not "job": Meta filed the "New job for you" wording as Marketing. No footer in any language.
- en: The complaint "{{1}}" has been assigned to you. Open it to see the flat or area and the details.
- hi: शिकायत "{{1}}" आपको सौंपी गई है। फ़्लैट या जगह और पूरी जानकारी देखने के लिए इसे खोलें।
- mr: तक्रार "{{1}}" तुम्हाला सोपवली आहे. फ्लॅट किंवा जागा आणि संपूर्ण माहिती पाहण्यासाठी ती उघडा.

## complaint_work_started_v2 (to the resident): {{1}} title
- en: Work on your complaint "{{1}}" has started.
- hi: आपकी शिकायत "{{1}}" पर काम शुरू हो गया है।
- mr: तुमच्या "{{1}}" या तक्रारीवर काम सुरू झाले आहे.

## complaint_resolved_v2 (to the resident): {{1}} title
- en: Your complaint "{{1}}" is marked as fixed. If it is, please close it. If not, add a comment saying what is still wrong.
- hi: आपकी शिकायत "{{1}}" ठीक हो गई बताई गई है। अगर सच में ठीक है तो इसे बंद करें, नहीं तो टिप्पणी में लिखें कि क्या अब भी ठीक नहीं है।
- mr: तुमची तक्रार "{{1}}" दुरुस्त झाली असे नोंदवले आहे. खरंच झाली असेल तर ती बंद करा, नसेल तर काय अजून बिघडले आहे ते टिप्पणीत लिहा.

## complaint_rejected_v2 (to the resident): {{1}} title, {{2}} reason (sample "Not a society matter")
Meta refuses a body that ends with a variable, so the reason sits inside quotes with text after it.
- en: Your complaint "{{1}}" was not accepted. The reason given: "{{2}}". Open it for the details.
- hi: आपकी शिकायत "{{1}}" स्वीकार नहीं की गई। बताया गया कारण: "{{2}}"। पूरी जानकारी के लिए इसे खोलें।
- mr: तुमची तक्रार "{{1}}" स्वीकारली गेली नाही. दिलेले कारण: "{{2}}". संपूर्ण माहितीसाठी ती उघडा.

## complaint_comment_v2 (to the other side): {{1}} title
- en: New comment on the complaint "{{1}}". Open it to read and reply.
- hi: शिकायत "{{1}}" पर नई टिप्पणी आई है। पढ़ने और जवाब देने के लिए इसे खोलें।
- mr: "{{1}}" या तक्रारीवर नवीन टिप्पणी आली आहे. वाचण्यासाठी आणि उत्तर देण्यासाठी ती उघडा.

## complaint_on_hold_v2 (to the resident): {{1}} title, {{2}} how long, in the resident's language (samples "5 hours", "5 घंटे", "5 तासांसाठी")
The three below are new and approved by Meta (2026-12-23); Hindi and Marathi reviewed by a native speaker. They have no first
version: the app adds `_v2` to every complaint template.
- en: Your complaint "{{1}}" has been put on hold for {{2}}. We'll message you again when it is fixed.
- hi: आपकी शिकायत "{{1}}" को {{2}} के लिए होल्ड पर रखा गया है। ठीक होते ही हम आपको फिर बताएँगे।
- mr: तुमची तक्रार "{{1}}" {{2}} होल्डवर ठेवली आहे. दुरुस्त झाली की आम्ही पुन्हा कळवू.

## complaint_needs_estimate_v2 (to the staff member or tower manager): {{1}} title
- en: The complaint "{{1}}" has been waiting for your answer for 15 minutes. Open it and say how long it will take.
- hi: शिकायत "{{1}}" 15 मिनट से आपके जवाब का इंतज़ार कर रही है। इसे खोलें और बताएँ कि कितना समय लगेगा।
- mr: तक्रार "{{1}}" 15 मिनिटांपासून तुमच्या उत्तराची वाट पाहत आहे. ती उघडा आणि किती वेळ लागेल ते सांगा.

## complaint_unassigned_v2 (to the society admin and the tower's manager): {{1}} title
- en: The complaint "{{1}}" has been waiting for 15 minutes and nobody is assigned to it. Open it to assign someone.
- hi: शिकायत "{{1}}" 15 मिनट से इंतज़ार में है और किसी को सौंपी नहीं गई है। किसी को सौंपने के लिए इसे खोलें।
- mr: तक्रार "{{1}}" 15 मिनिटांपासून प्रतीक्षेत आहे आणि कोणालाही सोपवलेली नाही. कोणाला तरी सोपवण्यासाठी ती उघडा.

## signup_waiting (to the society admins and the platform owner): {{1}} name, {{2}} flat (for a staff sign-up "Staff", "स्टाफ़" or "कर्मचारी"; staff are approved in the app, where their towers are picked), {{3}} phone number
Samples: "Asha Patil", "B2-503", "+919876543210". Not the button above but two others, in this order: a **quick reply**
(en "Approve", hi "मंज़ूर करें", mr "मंजूर करा"), then a **URL button** with the fixed address
`https://gardencityseva.com/signups` (en "Open in app", hi "ऐप में खोलें", mr "ॲपमध्ये उघडा"). `\n` is a new line.
- en: A new sign-up is waiting for your approval.\nName: {{1}}\nFlat: {{2}}\nPhone: {{3}}\nPlease check the details before approving.
- hi: एक नया पंजीकरण आपकी मंज़ूरी का इंतज़ार कर रहा है।\nनाम: {{1}}\nफ़्लैट: {{2}}\nफ़ोन: {{3}}\nमंज़ूर करने से पहले जानकारी जाँच लें।
- mr: एक नवीन नोंदणी तुमच्या मंजुरीच्या प्रतीक्षेत आहे.\nनाव: {{1}}\nफ्लॅट: {{2}}\nफोन: {{3}}\nमंजूर करण्यापूर्वी माहिती तपासा.

## login_code (after Meta business verification)
Category **Authentication**, language **en**, "Copy code" button; Meta writes the text itself ("{{1}} is your
verification code."). Add the security disclaimer and a 5-minute expiry. Then set `WHATSAPP_LOGIN_CODES=true`.
