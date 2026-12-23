# Scénario de test — SYS-13 · Interface plus sobre, caisse sans défilement et coûts d'achat réservés

Statut : tests automatiques passés en CI, sauf le cas 4 (☐) · Vérifié à la main le 23/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée du jour ouverte ; un administrateur, une vendeuse, un livreur ; des articles avec et sans coût d'achat.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Caisse

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Petit écran | 3 articles, 1366 × 768 | « Encaisser » visible sans défiler | `pos-ticket.spec.ts` « garde le paiement, le total et « Encaisser » hors de la zone d'articles qui défile » | ✅ auto | ✅ main |
| 1b | Écran de la boutique | 1700 × 960, vendeuse | idem, 3 lignes visibles | idem | ✅ auto | ✅ main |
| 1c | Téléphone | 390 × 844 | total et bouton fixes au bas de l'écran | — (à la main) | — | ✅ main |
| 1d | Notification | ticket mis en attente (F8) | message en haut de l'écran, bouton libre | — (à la main) | — | ✅ main |

## Menu et textes

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Réduire puis rouvrir | clic sur le bouton du haut | un seul bouton, `aria-expanded` à jour | `main-layout.spec.ts` « should collapse and expand the menu from the single button of the top bar » | ✅ auto | ✅ main |
| 2b | Téléphone | 390 px | le même bouton ouvre le tiroir | — (à la main) | — | ✅ main |
| 3 | Accords | 1 article, 2 articles, 0 vente | « 1 article », « 2 articles », « 0 vente » | `plural-translate-parser.spec.ts` | ✅ auto | ✅ main |
| 3b | Tournée de tous les écrans | administrateur, vendeuse, livreur ; 1366 et 390 px ; clair et sombre | aucun débordement, aucune erreur | — (à la main) | — | ✅ main |

## Coûts d'achat réservés

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 4 | Stock d'un article | coût 3 000 | administrateur : 3000 ; vendeuse : `null`, seuil toujours lu | `StockSecurityIT.getStock_purchaseCost_isReadByTheAdministratorOnly` | ☐ | ✅ main |
| 4b | Fiche article | coût 3 120,5 | vendeuse : `null` | `ArticleSecurityIT.getArticle_withSellerRole_hidesThePurchaseCost` | ✅ auto | ✅ main |
| 4c | Réception par une vendeuse | 2 unités | 201, coût enregistré mais non renvoyé | `SupplierReceiptIT.receive_costEnteredBySeller_isReplacedByTheCostOfTheArticleSheet` | ✅ auto | ☐ |
| 4d | Export Excel du stock | 10 unités à 3 000 | vendeuse : quantités, colonne « Valeur » vide | `StockExportIT.exportStocks_xlsxBySeller_hasTheQuantitiesButNoValue` | ✅ auto | ✅ main |
| 4e | Sans session, coût inconnu | — | `null` | `PurchaseCostSerializerTest` | ✅ auto | — |
| 4f | Écrans de la vendeuse | Stocks, fiche article | ni colonne « Valeur » ni coût | `stock-page.spec.ts`, `article-detail-page.spec.ts` | ✅ auto | ✅ main |

## Sécurité et erreurs

- 401 et 403 inchangés : `StockSecurityIT`, `ArticleSecurityIT`, `SupplierReceiptIT`.
- Coût glissé par une vendeuse dans une réception : ignoré (cas 4c).

## Résultat de l'exécution

- À la main le 23/12/2026, sur une base de démonstration : cas ✅ main ci-dessus.
- CI du 23/12/2026 : 1 176 tests d'interface verts ; 1 202 tests d'intégration verts sur 1 203. Le cas 4 lisait un champ
  absent de la réponse : test corrigé, à relancer.
