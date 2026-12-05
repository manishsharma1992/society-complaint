-- WhatsApp updates are opt-in (DPDP consent): when the user last agreed (kept after they turn updates off, as
-- the record of consent) and when they turned them off after that (null while they are on).
-- The language their messages come in, one of the web app's three.
ALTER TABLE app_user ADD COLUMN whatsapp_updates_at TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN whatsapp_stopped_at TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN language VARCHAR(2) NOT NULL DEFAULT 'en';
