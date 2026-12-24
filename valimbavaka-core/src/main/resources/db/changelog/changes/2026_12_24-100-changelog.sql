-- liquibase formatted sql

-- changeset randy:2026_12_24-100-1
-- comment: DEP-02 - decaissement : especes remises a quelqu'un (le chef, la banque), ni depense ni ecart de caisse
ALTER TABLE expenses
    DROP CONSTRAINT ck_expenses_category;
ALTER TABLE expenses
    ADD CONSTRAINT ck_expenses_category
        CHECK (category IN ('MEAL', 'TRANSPORT', 'SUPPLIES', 'MAINTENANCE', 'OTHER', 'WITHDRAWAL')),
    ADD CONSTRAINT ck_expenses_withdrawal
        CHECK (category <> 'WITHDRAWAL' OR (payment_method = 'CASH' AND beneficiary IS NOT NULL));
-- rollback ALTER TABLE expenses DROP CONSTRAINT ck_expenses_withdrawal, DROP CONSTRAINT ck_expenses_category;
-- rollback ALTER TABLE expenses ADD CONSTRAINT ck_expenses_category CHECK (category IN ('MEAL', 'TRANSPORT', 'SUPPLIES', 'MAINTENANCE', 'OTHER'));

-- changeset randy:2026_12_24-100-2
-- comment: DEP-02 - decaissements deduits des especes attendues, figes au verrouillage ; 0 pour les journees deja comptees
ALTER TABLE day_closing_cash
    ADD COLUMN withdrawals_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN withdrawals_amount;
