-- liquibase formatted sql

-- changeset mana:2026_12_21-30-1
-- comment: COM-05 - commission calculee sur la marge alors qu'une ligne de vente n'a aucun cout d'achat connu ; reprise : ventes a la marge dont une ligne n'a pas de cout fige
ALTER TABLE commissions
    ADD COLUMN is_cost_missing BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE commissions c
SET is_cost_missing = TRUE
WHERE c.source_type = 'SALE'
  AND c.calculation_base = 'MARGIN'
  AND EXISTS (SELECT 1 FROM sale_lines l WHERE l.sale_id = c.source_id AND l.unit_cost IS NULL);
-- rollback ALTER TABLE commissions DROP COLUMN is_cost_missing;
