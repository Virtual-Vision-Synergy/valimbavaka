-- liquibase formatted sql

-- changeset randy:2026_12_22-60-1
-- comment: DEP-01 - depenses internes (repas, transport...) : une depense ne se supprime pas, elle s'annule avec un motif
CREATE SEQUENCE expense_number_seq;
CREATE TABLE expenses
(
    id                UUID           NOT NULL,
    number            VARCHAR(20)    NOT NULL,
    business_date     DATE           NOT NULL,
    stock_location_id UUID           NOT NULL,
    amount            NUMERIC(19, 2) NOT NULL,
    category          VARCHAR(20)    NOT NULL,
    payment_method    VARCHAR(20)    NOT NULL,
    reason            VARCHAR(200)   NOT NULL,
    beneficiary       VARCHAR(100),
    recorded_by_name  VARCHAR(201)   NOT NULL,
    status            VARCHAR(20)    NOT NULL,
    cancel_reason     VARCHAR(200),
    cancelled_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ    NOT NULL,
    updated_at        TIMESTAMPTZ    NOT NULL,
    created_by        UUID,
    updated_by        UUID,
    version           BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_expenses PRIMARY KEY (id),
    CONSTRAINT uq_expenses_number UNIQUE (number),
    CONSTRAINT fk_expenses_stock_location FOREIGN KEY (stock_location_id) REFERENCES stock_locations (id),
    CONSTRAINT ck_expenses_amount CHECK (amount > 0),
    CONSTRAINT ck_expenses_category CHECK (category IN ('MEAL', 'TRANSPORT', 'SUPPLIES', 'MAINTENANCE', 'OTHER')),
    CONSTRAINT ck_expenses_payment_method CHECK (payment_method IN ('CASH', 'MVOLA', 'ORANGE_MONEY', 'CARD')),
    CONSTRAINT ck_expenses_status CHECK (status IN ('VALIDATED', 'CANCELLED')),
    CONSTRAINT ck_expenses_cancelled CHECK (
        (status = 'CANCELLED') = (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL)
    )
);
CREATE INDEX idx_expenses_business_date ON expenses (business_date);
-- rollback DROP TABLE expenses;
-- rollback DROP SEQUENCE expense_number_seq;

-- changeset randy:2026_12_22-60-2
-- comment: DEP-01 - depenses en especes deduites des especes attendues a la cloture, figees au verrouillage ; 0 pour les journees deja comptees
ALTER TABLE day_closing_cash
    ADD COLUMN expenses_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN expenses_amount;

-- changeset randy:2026_12_22-60-3
-- comment: DEP-01 - administrateur et vendeuse saisissent et lisent les depenses, seul l'administrateur annule
INSERT INTO permissions (id, code, description, created_at, updated_at)
VALUES (gen_random_uuid(), 'expenses.read', 'Consulter les dépenses internes', now(), now()),
       (gen_random_uuid(), 'expenses.create', 'Enregistrer une dépense interne', now(), now()),
       (gen_random_uuid(), 'expenses.cancel', 'Annuler une dépense interne', now(), now());
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
         JOIN permissions p ON p.code IN ('expenses.read', 'expenses.create', 'expenses.cancel')
WHERE r.name = 'ADMIN'
   OR (r.name = 'SELLER' AND p.code <> 'expenses.cancel');
-- rollback DELETE FROM role_permissions WHERE permission_id IN (SELECT id FROM permissions WHERE code IN ('expenses.read', 'expenses.create', 'expenses.cancel'));
-- rollback DELETE FROM permissions WHERE code IN ('expenses.read', 'expenses.create', 'expenses.cancel');
