# Guide — VTE-11 · Caisse en 3 étapes

[description](description.md) · [scénario](scenario-test.md)

> Depuis la v1.8.0, les étapes sont remplacées par un seul formulaire et une vérification :
> [VTE-15](../VTE-15/guide.md).

## Où regarder

| Besoin | Référence |
|---|---|
| Étape en cours, refus du serveur, dernière vente | `features/pos/data-access/pos-flow.ts`, `PosFlow` (fourni par `PosPage`) |
| Enchaînement et raccourcis | `features/pos/pages/pos-page/pos-page.ts`, `toPayment`, `toItems`, `advance`, `recorded` |
| Panier : quantité tapée, retrait, articles manquants | `features/pos/data-access/pos-cart.ts`, `setQuantity`, `remove`, `refresh`, `shortages` |
| Monnaie selon le net du serveur | `features/pos/data-access/finished-sale.ts`, `finishSale` |
| Billets proposés | `features/pos/data-access/cash-suggestions.ts` |
| Écrans | composants `pos-ticket` (articles), `pos-payment` et `pos-recap` (paiement), `pos-done` (terminé), `pos-steps` |

## À savoir

- `readyToPay` ouvre le paiement, `canCheckout` ouvre l'encaissement : ne pas confondre.
- `finishSale` est appelé avant `cart.clear()` : il lit le montant reçu dans le panier.
- Le serveur reste seul juge du prix et du stock. Après un refus, `refreshCatalog` relit les deux et garde les quantités.
- Le stock du catalogue baisse localement après chaque vente (`afterSale`) ; il est relu à l'ouverture de la caisse, à la
  reprise d'un ticket et après un refus.
- Aucune route ni table nouvelle : `POST /api/v1/sales` est inchangé.

## Pièges

- Ajouter un raccourci : `pos-shortcuts.ts`, puis `run` ; dire à quelle étape il agit.
- Une seule action principale par étape : le bouton « Imprimer » est secondaire.
