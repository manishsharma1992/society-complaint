# Switching on WhatsApp login codes (Garden City Seva)

Approved by the owner on 2026-12-18. Meta has verified the business, so authentication templates are possible.

## Why
Until now a resident's login code only went to the server log. Sending it by WhatsApp lets real residents log in
without the owner reading codes out.

## Goals, non-goals, anti-goals
- Goal: a resident types their number on gardencityseva.com and gets the code on WhatsApp.
- Not now: SMS, delivery receipts, a resend queue, and anything on the feed, which has its own number and login.
- Failure even if it works: a code for a demo account reaching a stranger, or the Seva number messaging strangers.

## What already existed
`WhatsAppOtpSender` (in `app`) sends the template `login_code` when `WHATSAPP_LOGIN_CODES=true`.

## Approaches for limiting code requests
The existing limit is 5 codes per hour per phone, with none per caller.

| | Approach | Trade-off | |
|---|---|---|---|
| A | Nginx limit per address | No Java, no table. Someone with many addresses gets around it | **Picked** |
| B | Limit in the app, also for the whole site | More code, and one attacker could block everyone's login | Rejected |

## Changes
1. `OtpLoginService` never sends a code to a demo number (9000000001-4), whatever the sender. This holds without
   `OTP_DEMO_CODE` too: otherwise the real holder of 9000000001 could log in as the demo society admin. Without the
   demo code, demo numbers cannot log in at all.
2. Nginx (`deploy/nginx/login-code-limit.conf`, both sites): 20 code requests at once per address, then one every
   20 seconds; beyond that 429, which the login page shows as "Too many attempts".
3. Seva's login page and privacy policy say codes come on WhatsApp (they said SMS); the policy names Meta.

## Rollout
1. Owner: in WhatsApp Manager, account Garden City Seva (1863148831380868), submit `login_code`: Authentication,
   English (`en`), Copy code button, security disclaimer, 5-minute expiry. Check a payment method is set.
2. Deploy the backend (`deploy/deploy.sh seva`) and Nginx (`deploy/deploy.sh seva setup`).
3. Once the template is approved: in `/etc/society-complaint/complaint.env` check `WHATSAPP_ACCESS_TOKEN` and
   `WHATSAPP_PHONE_NUMBER_ID=1544419168744348`, set `WHATSAPP_LOGIN_CODES=true`, restart `complaint-service`.
4. Deploy the web app (`deploy/deploy.sh seva frontend`) right after, not before: its text promises WhatsApp.
5. Test with the owner's phone, staying logged in on another device, then with 5-10 residents.
6. Before opening to everyone: remove the demo users, then `OTP_DEMO_CODE`, and the SMOKE TEST complaints.

To undo: set `WHATSAPP_LOGIN_CODES=false` and restart; codes go to the server log again.

## Known limits
- If Meta refuses a message, the log has a warning without the code, and the person sees "sent". If Meta accepts it
  but cannot deliver it, nothing is logged.
- People without WhatsApp cannot log in. The pilot shows whether SMS is worth adding.
