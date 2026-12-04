# WhatsApp templates (Garden City Seva)

Submit these in WhatsApp Manager (business.facebook.com → WhatsApp Manager → Message templates), account
**Garden City Seva**. The app sends them by name and language code (`en`, `hi`, `mr`), so names and the order of
`{{n}}` values must match exactly. Hindi and Marathi texts: have a native speaker review them before submitting.

Every complaint template: category **Utility**, one **URL button** with a dynamic suffix:
`https://gardencityseva.com/complaints/{{1}}` (sample: `42`). Button text: en "Open complaint",
hi "शिकायत खोलें", mr "तक्रार उघडा". Body samples: `{{1}}` = "Leaking tap in the kitchen", `{{2}}` as noted.
No promotional words: Meta moves such templates to Marketing (costlier) or suspends the number.

## complaint_assigned (to the resident) — {{1}} title, {{2}} staff member's name (sample "Raju")
- en: Your complaint "{{1}}" has been assigned to {{2}}. You will get a message when work starts.
- hi: आपकी शिकायत "{{1}}" {{2}} को सौंपी गई है। काम शुरू होने पर आपको संदेश मिलेगा।
- mr: तुमची तक्रार "{{1}}" {{2}} यांच्याकडे सोपवली आहे. काम सुरू झाल्यावर तुम्हाला संदेश येईल.

## job_assigned (to the staff member or tower manager) — {{1}} title
- en: A new job is assigned to you: "{{1}}". Open it to see where and what is needed.
- hi: आपको नया काम सौंपा गया है: "{{1}}"। कहाँ और क्या करना है, यह देखने के लिए इसे खोलें।
- mr: तुम्हाला नवीन काम दिले आहे: "{{1}}". कुठे आणि काय करायचे ते पाहण्यासाठी ते उघडा.

## complaint_work_started (to the resident) — {{1}} title
- en: Work has started on your complaint "{{1}}".
- hi: आपकी शिकायत "{{1}}" पर काम शुरू हो गया है।
- mr: तुमच्या तक्रारीवर "{{1}}" काम सुरू झाले आहे.

## complaint_resolved (to the resident) — {{1}} title
- en: Your complaint "{{1}}" is marked resolved. Please check and close it, or reopen it if it is not fixed.
- hi: आपकी शिकायत "{{1}}" हल हो गई बताई गई है। कृपया जाँचकर इसे बंद करें, या ठीक न हुई हो तो फिर से खोलें।
- mr: तुमची तक्रार "{{1}}" सोडवली असे नोंदवले आहे. कृपया तपासून ती बंद करा, किंवा दुरुस्त झाली नसेल तर पुन्हा उघडा.

## complaint_rejected (to the resident) — {{1}} title, {{2}} reason (sample "Not a society matter")
- en: Your complaint "{{1}}" was not accepted. Reason: {{2}}
- hi: आपकी शिकायत "{{1}}" स्वीकार नहीं की गई। कारण: {{2}}
- mr: तुमची तक्रार "{{1}}" स्वीकारली गेली नाही. कारण: {{2}}

## complaint_comment (to the other side) — {{1}} title
- en: There is a new comment on the complaint "{{1}}".
- hi: शिकायत "{{1}}" पर नई टिप्पणी है।
- mr: तक्रार "{{1}}" वर नवीन टिप्पणी आहे.

## login_code (after Meta business verification)
Category **Authentication**, language **en**, "Copy code" button; Meta writes the text itself ("{{1}} is your
verification code."). Add the security disclaimer and a 5-minute expiry. Then set `WHATSAPP_LOGIN_CODES=true`.
