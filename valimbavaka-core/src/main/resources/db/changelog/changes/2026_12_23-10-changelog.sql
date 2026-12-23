-- liquibase formatted sql

-- changeset randy:2026_12_23-10-1
-- comment: JR-06 - fond de caisse : monnaie laissee le soir (float_left_amount), reprise le lendemain dans les especes attendues (opening_float_amount, figee au verrouillage) ; 0 pour les journees deja comptees
ALTER TABLE day_closing_cash
    ADD COLUMN opening_float_amount NUMERIC(19, 2) NOT NULL DEFAULT 0,
    ADD COLUMN float_left_amount    NUMERIC(19, 2),
    ADD CONSTRAINT ck_day_closing_cash_opening_float CHECK (opening_float_amount >= 0),
    ADD CONSTRAINT ck_day_closing_cash_float_left CHECK (
        float_left_amount IS NULL
            OR (counted_amount IS NOT NULL AND float_left_amount BETWEEN 0 AND counted_amount)
    );
-- rollback ALTER TABLE day_closing_cash DROP CONSTRAINT ck_day_closing_cash_float_left;
-- rollback ALTER TABLE day_closing_cash DROP CONSTRAINT ck_day_closing_cash_opening_float;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN float_left_amount;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN opening_float_amount;
