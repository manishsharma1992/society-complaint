-- WhatsApp updates are opt-in (DPDP consent): the time the user agreed, null while they get none.
-- The language their messages come in, one of the web app's three.
ALTER TABLE app_user ADD COLUMN whatsapp_updates_at TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN language VARCHAR(2) NOT NULL DEFAULT 'en';
