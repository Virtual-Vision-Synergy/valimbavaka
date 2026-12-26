-- liquibase formatted sql

-- changeset randy:2026_12_26-98-1
-- comment: DEP-04 - decaissement prepare a la cloture, effectue quand l'administrateur confirme le montant recu
ALTER TABLE withdrawals
    ADD COLUMN prepared_at       TIMESTAMPTZ,
    ADD COLUMN received_amount   NUMERIC(19, 2),
    ADD COLUMN confirmed_by_name VARCHAR(201),
    ADD COLUMN confirmed_at      TIMESTAMPTZ,
    ADD COLUMN returned_on       DATE;
UPDATE withdrawals SET received_amount = amount WHERE status = 'VALIDATED';
ALTER TABLE withdrawals
    DROP CONSTRAINT ck_withdrawals_status,
    ADD CONSTRAINT ck_withdrawals_status CHECK (status IN ('PREPARED', 'VALIDATED', 'CANCELLED')),
    ADD CONSTRAINT ck_withdrawals_prepared CHECK (status <> 'PREPARED' OR prepared_at IS NOT NULL),
    ADD CONSTRAINT ck_withdrawals_received CHECK (received_amount >= 0),
    ADD CONSTRAINT ck_withdrawals_returned CHECK (returned_on IS NULL OR status = 'CANCELLED');
CREATE UNIQUE INDEX uq_withdrawals_prepared_till ON withdrawals (business_date, stock_location_id)
    WHERE prepared_at IS NOT NULL AND status <> 'CANCELLED';
CREATE INDEX idx_withdrawals_returned_on ON withdrawals (returned_on) WHERE returned_on IS NOT NULL;
-- rollback DROP INDEX idx_withdrawals_returned_on;
-- rollback DROP INDEX uq_withdrawals_prepared_till;
-- rollback UPDATE withdrawals SET status = 'VALIDATED', received_amount = amount WHERE status = 'PREPARED';
-- rollback ALTER TABLE withdrawals DROP CONSTRAINT ck_withdrawals_returned, DROP CONSTRAINT ck_withdrawals_received, DROP CONSTRAINT ck_withdrawals_prepared, DROP CONSTRAINT ck_withdrawals_status, ADD CONSTRAINT ck_withdrawals_status CHECK (status IN ('VALIDATED', 'CANCELLED'));
-- rollback ALTER TABLE withdrawals DROP COLUMN returned_on, DROP COLUMN confirmed_at, DROP COLUMN confirmed_by_name, DROP COLUMN received_amount, DROP COLUMN prepared_at;

-- changeset randy:2026_12_26-98-2
-- comment: DEP-04 - argent prepare le soir, sorti de la caisse du lendemain ; 0 pour les journees deja cloturees
ALTER TABLE day_closing_cash
    ADD COLUMN prepared_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN prepared_amount;

-- changeset randy:2026_12_26-98-3
-- comment: DEP-04 - ecart entre l'argent prepare et l'argent recu, a verifier comme un ecart de cloture
ALTER TABLE closing_gaps
    ADD COLUMN withdrawal_id UUID,
    ADD CONSTRAINT fk_closing_gaps_withdrawal FOREIGN KEY (withdrawal_id) REFERENCES withdrawals (id),
    DROP CONSTRAINT uq_closing_gaps_line,
    ADD CONSTRAINT uq_closing_gaps_line UNIQUE NULLS NOT DISTINCT (business_day_id, location_id, article_id, withdrawal_id);
-- rollback DELETE FROM closing_gaps WHERE withdrawal_id IS NOT NULL;
-- rollback ALTER TABLE closing_gaps DROP CONSTRAINT uq_closing_gaps_line, DROP CONSTRAINT fk_closing_gaps_withdrawal, DROP COLUMN withdrawal_id, ADD CONSTRAINT uq_closing_gaps_line UNIQUE NULLS NOT DISTINCT (business_day_id, location_id, article_id);

-- changeset randy:2026_12_26-98-4
-- comment: DEP-04 - la vendeuse prepare, seul l'administrateur confirme
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'withdrawals.prepare', 'Préparer un décaissement à la clôture', now(), now()),
       (gen_random_uuid(), 'withdrawals.confirm', 'Confirmer un décaissement préparé', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('withdrawals.prepare', 'withdrawals.confirm')
WHERE r.name = 'ADMIN'
   OR (r.name = 'SELLER' AND p.code = 'withdrawals.prepare');
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code IN ('withdrawals.prepare', 'withdrawals.confirm'));
-- rollback DELETE FROM permissions WHERE code IN ('withdrawals.prepare', 'withdrawals.confirm');
