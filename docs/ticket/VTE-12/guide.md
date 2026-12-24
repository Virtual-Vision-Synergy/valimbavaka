# Guide d'intégration — VTE-12 · Avoirs du jour comptés partout et vente jamais doublée

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Un avoir compte le jour où il est émis. Le résumé du jour donne les articles vendus, les articles rendus et le net. La
vente garde la clé de la requête qui l'a créée : un renvoi retrouve la première vente.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SaleDaySummaryRDto.returnedArticles`, `returnedQuantity`, `returnedAmount` | `GET /api/v1/sales/day-summary` | montants positifs ; ventes d'un jour précédent, remboursées ce jour ; suivent les filtres |
| `SaleDaySummaryRDto.netAmount` | idem | `amount` − `returnedAmount`, négatif si l'on a plus remboursé que vendu |
| `SaleDaySummaryRDto.quantity`, `amount`, `articles` | idem | inchangés : ce qui a été vendu |
| `Idempotency-Key` | `POST /api/v1/sales` | facultatif ; gardé dans `sales.request_key`, unique |

- Données : `sales.request_key` (vide pour les ventes passées), migration `2026_12_24-60`.
- `SaleService.createSale(request, requestKey)` cherche la clé avant de demander la journée ouverte.
- `IdempotencyStore` : réponses gardées 180 jours ; requêtes jamais terminées libérées au bout de 24 h, comme avant.
- `SaleAmounts` : plafond de 999 999 999 999,99 Ar par ligne, par coût d'achat de ligne et par sous-total.
- `PdfCellFormatter` : 3 décimales au plus pour une colonne sans format ; les montants en ont 2 et ne changent pas.
- Clôture : `ClosingFileWriter` ajoute la feuille « Articles rendus » et la partie du même nom dans le PDF, les jours où
  il y en a.

## Écritures hors ligne

| Écriture | Protection contre le doublon |
|---|---|
| Vente de la caisse | clé gardée avec la vente, sans limite de durée |
| Dépense, livraison, journée, stock, transfert, inventaire, production et autres saisies en file | clé gardée 180 jours |
| Avoir | jamais mis en file ; une facture n'a qu'un avoir (contrainte en base) |

## Points d'attention

- **Vente remboursée le jour même** : elle est annulée, donc absente des vendus comme des rendus.
- **Clé déjà connue** : la vente est rendue telle qu'elle est maintenant (201), même remboursée entre-temps.
- **Clé et compte** : la mémoire des réponses est propre à chaque compte ; la clé de la vente est unique pour tous.
- **Dépenses** : elles ne sont retirées que sans filtre. Avec un filtre, le net affiché est celui des ventes moins les
  retours, et n'apparaît que s'il y a des retours.
- **Commande à livrer** : le plafond de montant n'y est pas vérifié à la saisie, seulement à la vente.
