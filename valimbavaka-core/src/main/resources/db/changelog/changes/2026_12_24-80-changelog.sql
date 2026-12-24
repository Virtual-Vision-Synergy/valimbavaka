-- liquibase formatted sql

-- changeset randy:2026_12_24-80-1
-- comment: SRV-06 - la cloture lit les mouvements d'une journee sans parcourir tout l'historique
CREATE INDEX ix_stock_movements_occurred_at ON stock_movements (occurred_at);
-- rollback DROP INDEX ix_stock_movements_occurred_at;
