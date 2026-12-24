-- liquibase formatted sql

-- changeset randy:2026_12_24-90-1
-- comment: VTE-14 - part de la remise d'une vente accordee a la main par l'administrateur
ALTER TABLE sales
    ADD COLUMN special_discount_amount NUMERIC(19, 2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_sales_special_discount CHECK (special_discount_amount BETWEEN 0 AND discount_amount);
-- rollback ALTER TABLE sales DROP CONSTRAINT ck_sales_special_discount;
-- rollback ALTER TABLE sales DROP COLUMN special_discount_amount;
