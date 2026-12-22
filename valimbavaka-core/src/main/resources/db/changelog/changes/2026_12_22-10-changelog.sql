-- liquibase formatted sql

-- changeset mana:2026_12_22-10-1
-- comment: PRO-01 - remise en montant sur chaque article (ITEM_AMOUNT), en plus du montant retire une fois par commande (AMOUNT)
ALTER TABLE promotions DROP CONSTRAINT ck_promotions_kind;
ALTER TABLE promotions
    ADD CONSTRAINT ck_promotions_kind CHECK (kind IN ('PERCENT', 'AMOUNT', 'ITEM_AMOUNT', 'BUY_X'));
-- rollback ALTER TABLE promotions DROP CONSTRAINT ck_promotions_kind;
-- rollback UPDATE promotions SET kind = 'AMOUNT' WHERE kind = 'ITEM_AMOUNT';
-- rollback ALTER TABLE promotions ADD CONSTRAINT ck_promotions_kind CHECK (kind IN ('PERCENT', 'AMOUNT', 'BUY_X'));
