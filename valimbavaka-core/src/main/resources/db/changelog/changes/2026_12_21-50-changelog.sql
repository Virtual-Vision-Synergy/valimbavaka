-- liquibase formatted sql

-- changeset randy:2026_12_21-50-1 splitStatements:false
-- comment: SYS-13 - retour arriere vers la v1.0.0 : cette version ne connait pas sale_lines.net_total (NOT NULL) et chaque vente echouait ; la part nette absente prend le total de la ligne
CREATE FUNCTION fill_sale_line_net_total() RETURNS TRIGGER AS
$$
BEGIN
    NEW.net_total := COALESCE(NEW.net_total, NEW.line_total);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
-- rollback DROP FUNCTION fill_sale_line_net_total();

-- changeset randy:2026_12_21-50-2
-- comment: SYS-13 - applique la valeur par defaut a chaque ligne inseree sans part nette
CREATE TRIGGER trg_sale_lines_net_total
    BEFORE INSERT
    ON sale_lines
    FOR EACH ROW
EXECUTE FUNCTION fill_sale_line_net_total();
-- rollback DROP TRIGGER trg_sale_lines_net_total ON sale_lines;
