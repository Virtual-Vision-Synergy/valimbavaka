-- liquibase formatted sql

-- changeset randy:2026_12_24-60-1
-- comment: VTE-12 - cle d'envoi gardee avec la vente : un renvoi, meme tres tardif, rend la premiere vente
ALTER TABLE sales
    ADD COLUMN request_key UUID;
CREATE UNIQUE INDEX ux_sales_request_key ON sales (request_key);
-- rollback DROP INDEX ux_sales_request_key;
-- rollback ALTER TABLE sales DROP COLUMN request_key;

-- changeset randy:2026_12_24-60-2
-- comment: VTE-12 - les cles sont gardees 180 jours : l'effacement des requetes abandonnees ne relit pas tout
CREATE INDEX ix_idempotency_keys_unfinished ON idempotency_keys (created_at) WHERE response_status IS NULL;
-- rollback DROP INDEX ix_idempotency_keys_unfinished;
