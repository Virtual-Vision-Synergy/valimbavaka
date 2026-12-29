-- liquibase formatted sql

-- changeset randy:2026_12_29-100-1
-- comment: cle d'envoi gardee avec la depense, la reception, le decaissement et la prestation, comme pour la vente (VTE-12) : un renvoi, meme tres tardif, rend la premiere saisie
ALTER TABLE expenses
    ADD COLUMN request_key UUID;
ALTER TABLE supplier_receipts
    ADD COLUMN request_key UUID;
ALTER TABLE withdrawals
    ADD COLUMN request_key UUID;
ALTER TABLE service_records
    ADD COLUMN request_key UUID;
CREATE UNIQUE INDEX ux_expenses_request_key ON expenses (request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX ux_supplier_receipts_request_key ON supplier_receipts (request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX ux_withdrawals_request_key ON withdrawals (request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX ux_service_records_request_key ON service_records (request_key) WHERE request_key IS NOT NULL;
-- rollback DROP INDEX ux_service_records_request_key;
-- rollback DROP INDEX ux_withdrawals_request_key;
-- rollback DROP INDEX ux_supplier_receipts_request_key;
-- rollback DROP INDEX ux_expenses_request_key;
-- rollback ALTER TABLE service_records DROP COLUMN request_key;
-- rollback ALTER TABLE withdrawals DROP COLUMN request_key;
-- rollback ALTER TABLE supplier_receipts DROP COLUMN request_key;
-- rollback ALTER TABLE expenses DROP COLUMN request_key;
