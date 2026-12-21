-- liquibase formatted sql

-- changeset mana:2026_12_21-10-1
-- comment: FAC-01 - NIF inconnu : un texte de remplacement stocke a la place du NIF redevient absent (null), la ligne NIF est alors omise sur la facture et l'avoir
UPDATE invoices
SET issuer_nif = NULL
WHERE btrim(issuer_nif) IN ('', '[à compléter]', '[a completer]', '[hofenoina]');

UPDATE credit_notes
SET issuer_nif = NULL
WHERE btrim(issuer_nif) IN ('', '[à compléter]', '[a completer]', '[hofenoina]');
-- rollback SELECT 1;
