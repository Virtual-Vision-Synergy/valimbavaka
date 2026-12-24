-- liquibase formatted sql

-- changeset randy:2026_12_24-97-1
-- comment: JR-12 - especes comptees au-dela du fond de caisse garde, a remettre au chef ; 0 pour les journees deja comptees
ALTER TABLE day_closing_cash
    ADD COLUMN to_hand_over_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
-- rollback ALTER TABLE day_closing_cash DROP COLUMN to_hand_over_amount;
