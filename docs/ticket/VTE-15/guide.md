# Guide d'intégration — VTE-15 · Caisse en un seul formulaire

[description](description.md) · [scénario](scenario-test.md)

## Où regarder

| Besoin | Référence |
|---|---|
| Formulaire, vérification, vente terminée | `features/pos/data-access/pos-flow.ts`, `PosStep` (`FORM`, `CHECK`, `DONE`) |
| Enchaînement et raccourcis | `features/pos/pages/pos-page/pos-page.ts`, `verify`, `advance`, `dismiss`, `run` |
| Fenêtre de vérification | `features/pos/components/pos-check`, avec `pos-recap` puis `pos-done` |
| Ce qui manque pour encaisser | `features/pos/components/pos-payment`, `#pos-blocked` |
| Vente envoyée | `features/pos/data-access/finished-sale.ts`, `saleToRecord` |
| Tuiles de la page Ventes | `features/sales/components/day-payments`, entrée `cashExpenses` |

## À savoir

- Aucune route, table ni permission nouvelle : `POST /api/v1/sales` est inchangé. `cashExpenses` vient de `cashTotal` dans
  `GET /api/v1/expenses/summary`.
- Tant que la fenêtre est ouverte, le ticket ne change plus : F8, + et − sont ignorés.
- Une touche restée enfoncée n'enregistre rien : `PosCheck` ignore les répétitions.
- La disposition suit la largeur disponible (requêtes de conteneur) : trois colonnes, deux, puis une seule au téléphone.
