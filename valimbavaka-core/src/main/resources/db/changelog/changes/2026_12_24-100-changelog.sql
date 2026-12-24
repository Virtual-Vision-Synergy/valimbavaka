-- liquibase formatted sql

-- changeset randy:2026_12_24-100-1
-- comment: DEP-02 - decaissements : especes remises au chef ou a la banque, a part des depenses ; s'annulent, ne se suppriment pas
CREATE SEQUENCE withdrawal_number_seq;
CREATE TABLE withdrawals
(
    id                UUID           NOT NULL,
    number            VARCHAR(20)    NOT NULL,
    business_date     DATE           NOT NULL,
    stock_location_id UUID           NOT NULL,
    amount            NUMERIC(19, 2) NOT NULL,
    beneficiary       VARCHAR(100)   NOT NULL,
    reason            VARCHAR(200),
    recorded_by_name  VARCHAR(201)   NOT NULL,
    status            VARCHAR(20)    NOT NULL,
    cancel_reason     VARCHAR(200),
    cancelled_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ    NOT NULL,
    updated_at        TIMESTAMPTZ    NOT NULL,
    created_by        UUID,
    updated_by        UUID,
    version           BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_withdrawals PRIMARY KEY (id),
    CONSTRAINT uq_withdrawals_number UNIQUE (number),
    CONSTRAINT fk_withdrawals_stock_location FOREIGN KEY (stock_location_id) REFERENCES stock_locations (id),
    CONSTRAINT ck_withdrawals_amount CHECK (amount > 0),
    CONSTRAINT ck_withdrawals_status CHECK (status IN ('VALIDATED', 'CANCELLED')),
    CONSTRAINT ck_withdrawals_cancelled CHECK (
        (status = 'CANCELLED') = (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL)
    )
);
CREATE INDEX idx_withdrawals_business_date ON withdrawals (business_date);
-- rollback DROP TABLE withdrawals;
-- rollback DROP SEQUENCE withdrawal_number_seq;

-- changeset randy:2026_12_24-100-2
-- comment: DEP-02 - decaissements deduits des especes attendues, figes au verrouillage ; 0 pour les journees deja comptees
ALTER TABLE day_closing_cash
    ADD COLUMN withdrawals_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN withdrawals_amount;

-- changeset randy:2026_12_24-100-3
-- comment: DEP-02 - administrateur et vendeuse saisissent et lisent les decaissements, seul l'administrateur annule
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'withdrawals.read', 'Consulter les décaissements', now(), now()),
       (gen_random_uuid(), 'withdrawals.create', 'Enregistrer un décaissement', now(), now()),
       (gen_random_uuid(), 'withdrawals.cancel', 'Annuler un décaissement', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('withdrawals.read', 'withdrawals.create', 'withdrawals.cancel')
WHERE r.name = 'ADMIN'
   OR (r.name = 'SELLER' AND p.code <> 'withdrawals.cancel');
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code IN ('withdrawals.read', 'withdrawals.create', 'withdrawals.cancel'));
-- rollback DELETE FROM permissions WHERE code IN ('withdrawals.read', 'withdrawals.create', 'withdrawals.cancel');
