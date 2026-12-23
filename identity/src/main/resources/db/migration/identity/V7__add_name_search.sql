-- Finding a resident by name, also half typed or misspelt: the index serves <% (word similarity) and ILIKE.
-- In public, so its functions and operators are found whatever schema a query runs in.
CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA public;

CREATE INDEX ix_app_user_name_trgm ON app_user USING gin (name public.gin_trgm_ops);
