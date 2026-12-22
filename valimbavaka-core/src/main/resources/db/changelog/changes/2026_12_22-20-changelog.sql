-- liquibase formatted sql

-- changeset mana:2026_12_22-20-1
-- comment: LIV-01 / PRO-02 - remise de la promotion automatique figee a la creation d'une commande a livrer (0 pour les commandes existantes)
ALTER TABLE delivery_orders ADD COLUMN discount_amount NUMERIC(14, 2) NOT NULL DEFAULT 0;
ALTER TABLE delivery_orders ADD COLUMN promotion_id UUID;
ALTER TABLE delivery_orders
    ADD CONSTRAINT ck_delivery_orders_discount_amount CHECK (discount_amount >= 0);
ALTER TABLE delivery_orders
    ADD CONSTRAINT fk_delivery_orders_promotion FOREIGN KEY (promotion_id) REFERENCES promotions (id);
CREATE INDEX ix_delivery_orders_promotion ON delivery_orders (promotion_id) WHERE promotion_id IS NOT NULL;
ALTER TABLE delivery_order_lines ADD COLUMN discount_share NUMERIC(14, 2) NOT NULL DEFAULT 0;
ALTER TABLE delivery_order_lines
    ADD CONSTRAINT ck_delivery_order_lines_discount_share CHECK (discount_share >= 0);
-- rollback ALTER TABLE delivery_order_lines DROP COLUMN discount_share;
-- rollback ALTER TABLE delivery_orders DROP COLUMN promotion_id;
-- rollback ALTER TABLE delivery_orders DROP COLUMN discount_amount;
