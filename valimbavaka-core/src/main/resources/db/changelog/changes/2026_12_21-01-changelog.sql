-- liquibase formatted sql

-- changeset mana:2026_12_21-01-1
-- comment: RPT-04 / RPT-05 - part nette de chaque ligne de vente (total de ligne moins sa part de la remise) : la somme des lignes egale toujours le total de la vente ; reprise des ventes existantes au prorata des totaux de ligne
ALTER TABLE sale_lines
    ADD COLUMN net_total NUMERIC(19, 2);

UPDATE sale_lines l
SET net_total = l.line_total - share.amount
FROM (SELECT c.sale_id,
             c.line_number,
             CASE
                 WHEN c.subtotal = 0 THEN 0
                 ELSE ROUND(c.discount_amount * c.running / c.subtotal, 2)
                     - ROUND(c.discount_amount * (c.running - c.line_total) / c.subtotal, 2)
                 END AS amount
      FROM (SELECT sl.sale_id,
                   sl.line_number,
                   sl.line_total,
                   s.subtotal,
                   s.discount_amount,
                   SUM(sl.line_total) OVER (PARTITION BY sl.sale_id ORDER BY sl.line_number) AS running
            FROM sale_lines sl
                     JOIN sales s ON s.id = sl.sale_id) c) share
WHERE share.sale_id = l.sale_id
  AND share.line_number = l.line_number;

ALTER TABLE sale_lines
    ALTER COLUMN net_total SET NOT NULL;
ALTER TABLE sale_lines
    ADD CONSTRAINT ck_sale_lines_net_total CHECK (net_total >= 0 AND net_total <= line_total);
-- rollback ALTER TABLE sale_lines DROP CONSTRAINT ck_sale_lines_net_total;
-- rollback ALTER TABLE sale_lines DROP COLUMN net_total;

-- changeset mana:2026_12_21-01-2
-- comment: FAC-04 - journee de l'avoir emis apres la cloture de la journee de vente : la vente passe a REVERSED et compte en negatif a cette date, sans toucher a la journee close
ALTER TABLE sales
    ADD COLUMN reversed_on DATE;
ALTER TABLE sales
    ADD CONSTRAINT ck_sales_reversed_on
        CHECK (reversed_on IS NULL OR (status = 'REVERSED' AND reversed_on > business_date));
CREATE INDEX ix_sales_reversed_on ON sales (reversed_on) WHERE reversed_on IS NOT NULL;
-- rollback DROP INDEX ix_sales_reversed_on;
-- rollback ALTER TABLE sales DROP CONSTRAINT ck_sales_reversed_on;
-- rollback ALTER TABLE sales DROP COLUMN reversed_on;
