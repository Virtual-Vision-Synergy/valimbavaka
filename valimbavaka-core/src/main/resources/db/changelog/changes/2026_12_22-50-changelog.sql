-- liquibase formatted sql

-- changeset mana:2026_12_22-50-1
-- comment: VTE-05 - reglement en plusieurs modes : montant paye avec chaque mode, la somme fait le total de la vente ; une vente deja enregistree a un seul reglement, son total
CREATE TABLE sale_payments
(
    sale_id        UUID           NOT NULL,
    line_number    INTEGER        NOT NULL,
    payment_method VARCHAR(20)    NOT NULL,
    amount         NUMERIC(19, 2) NOT NULL,
    CONSTRAINT pk_sale_payments PRIMARY KEY (sale_id, line_number),
    CONSTRAINT uq_sale_payments_method UNIQUE (sale_id, payment_method),
    CONSTRAINT fk_sale_payments_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT ck_sale_payments_amount CHECK (amount >= 0),
    CONSTRAINT ck_sale_payments_payment_method CHECK (payment_method IN ('CASH', 'MVOLA', 'ORANGE_MONEY', 'CARD', 'ON_DELIVERY'))
);
INSERT INTO sale_payments (sale_id, line_number, payment_method, amount)
SELECT id, 0, payment_method, total
FROM sales;
-- rollback DROP TABLE sale_payments;

-- changeset mana:2026_12_22-50-2
-- comment: VTE-05 - reglements imprimes sur la facture, figes a l'emission ; les factures deja emises ne changent pas (un seul reglement, leur total)
CREATE TABLE invoice_payments
(
    invoice_id     UUID           NOT NULL,
    line_number    INTEGER        NOT NULL,
    payment_method VARCHAR(20)    NOT NULL,
    amount         NUMERIC(19, 2) NOT NULL,
    CONSTRAINT pk_invoice_payments PRIMARY KEY (invoice_id, line_number),
    CONSTRAINT uq_invoice_payments_method UNIQUE (invoice_id, payment_method),
    CONSTRAINT fk_invoice_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT ck_invoice_payments_amount CHECK (amount >= 0)
);
INSERT INTO invoice_payments (invoice_id, line_number, payment_method, amount)
SELECT id, 0, payment_method, total
FROM invoices;
-- rollback DROP TABLE invoice_payments;

-- changeset mana:2026_12_22-50-3
-- comment: VTE-05 - livre des ventes : detail des reglements d'une vente payee en plusieurs modes (vide sinon), en negatif sur un avoir, a zero sur une facture annulee
CREATE OR REPLACE VIEW sales_book_entries AS
SELECT i.id,
       CAST('INVOICE' AS VARCHAR(20))                                              AS entry_type,
       i.number,
       CAST(NULL AS VARCHAR(20))                                                   AS invoice_number,
       i.sale_number,
       i.business_date,
       i.issued_at,
       i.sales_channel_label,
       i.seller_name,
       i.payment_method,
       CAST(i.status AS VARCHAR(20))                                               AS status,
       CAST(NULL AS VARCHAR(500))                                                  AS reason,
       CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.subtotal END AS NUMERIC(19, 2)) AS subtotal,
       CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.discount_amount END AS NUMERIC(19, 2)) AS discount_amount,
       CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.total END AS NUMERIC(19, 2)) AS total,
       (SELECT string_agg(p.payment_method || ':' || CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE p.amount END AS NUMERIC(19, 2)), ',' ORDER BY p.line_number)
        FROM invoice_payments p
        WHERE p.invoice_id = i.id
        HAVING count(*) > 1) AS payment_detail
FROM invoices i
UNION ALL
SELECT c.id,
       CAST('CREDIT_NOTE' AS VARCHAR(20)),
       c.number,
       c.invoice_number,
       c.sale_number,
       c.business_date,
       c.issued_at,
       i.sales_channel_label,
       i.seller_name,
       i.payment_method,
       CAST(NULL AS VARCHAR(20)),
       c.reason,
       CAST(-c.subtotal AS NUMERIC(19, 2)),
       CAST(-c.discount_amount AS NUMERIC(19, 2)),
       CAST(-c.total AS NUMERIC(19, 2)),
       (SELECT string_agg(p.payment_method || ':' || CAST(-p.amount AS NUMERIC(19, 2)), ',' ORDER BY p.line_number)
        FROM invoice_payments p
        WHERE p.invoice_id = i.id
        HAVING count(*) > 1)
FROM credit_notes c
         JOIN invoices i ON i.id = c.invoice_id;
-- rollback DROP VIEW sales_book_entries;
-- rollback CREATE VIEW sales_book_entries AS
-- rollback SELECT i.id,
-- rollback        CAST('INVOICE' AS VARCHAR(20))                                              AS entry_type,
-- rollback        i.number,
-- rollback        CAST(NULL AS VARCHAR(20))                                                   AS invoice_number,
-- rollback        i.sale_number,
-- rollback        i.business_date,
-- rollback        i.issued_at,
-- rollback        i.sales_channel_label,
-- rollback        i.seller_name,
-- rollback        i.payment_method,
-- rollback        CAST(i.status AS VARCHAR(20))                                               AS status,
-- rollback        CAST(NULL AS VARCHAR(500))                                                  AS reason,
-- rollback        CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.subtotal END AS NUMERIC(19, 2)) AS subtotal,
-- rollback        CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.discount_amount END AS NUMERIC(19, 2)) AS discount_amount,
-- rollback        CAST(CASE WHEN i.status = 'CANCELLED' THEN 0 ELSE i.total END AS NUMERIC(19, 2)) AS total
-- rollback FROM invoices i
-- rollback UNION ALL
-- rollback SELECT c.id,
-- rollback        CAST('CREDIT_NOTE' AS VARCHAR(20)),
-- rollback        c.number,
-- rollback        c.invoice_number,
-- rollback        c.sale_number,
-- rollback        c.business_date,
-- rollback        c.issued_at,
-- rollback        i.sales_channel_label,
-- rollback        i.seller_name,
-- rollback        i.payment_method,
-- rollback        CAST(NULL AS VARCHAR(20)),
-- rollback        c.reason,
-- rollback        CAST(-c.subtotal AS NUMERIC(19, 2)),
-- rollback        CAST(-c.discount_amount AS NUMERIC(19, 2)),
-- rollback        CAST(-c.total AS NUMERIC(19, 2))
-- rollback FROM credit_notes c
-- rollback          JOIN invoices i ON i.id = c.invoice_id;
