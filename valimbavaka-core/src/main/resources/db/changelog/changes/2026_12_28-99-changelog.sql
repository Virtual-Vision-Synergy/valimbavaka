-- liquibase formatted sql

-- changeset randy:2026_12_28-99-1
-- comment: COM-08 - commission validee puis annulee avec sa vente : date a laquelle l'administrateur l'a declaree reglee
ALTER TABLE commissions
    ADD COLUMN settled_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_commissions_settled_at
        CHECK (settled_at IS NULL OR (status = 'CANCELLED' AND validated_at IS NOT NULL));
-- rollback ALTER TABLE commissions DROP CONSTRAINT ck_commissions_settled_at, DROP COLUMN settled_at;
