# Scénario de test — SYS-13 · Interface plus sobre, caisse sans défilement et coûts d'achat réservés

Statut : tests automatiques passés en CI, sauf les cas 5b et 5e (☐) · Vérifié à la main le 23/12/2026 · [description](description.md) · [guide](guide.md)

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
| 4 | Stock d'un article | coût 3 000 | administrateur : 3000 ; vendeuse : `null`, seuil toujours lu | `StockSecurityIT.getStock_purchaseCost_isReadByTheAdministratorOnly` | ✅ auto | ✅ main |
| 4b | Fiche article | coût 3 120,5 | vendeuse : `null` | `ArticleSecurityIT.getArticle_withSellerRole_hidesThePurchaseCost` | ✅ auto | ✅ main |
| 4c | Réception par une vendeuse | 2 unités | 201, coût enregistré mais non renvoyé | `SupplierReceiptIT.receive_costEnteredBySeller_isReplacedByTheCostOfTheArticleSheet` | ✅ auto | ☐ |
| 4d | Export Excel du stock | 10 unités à 3 000 | vendeuse : quantités, colonne « Valeur » vide | `StockExportIT.exportStocks_xlsxBySeller_hasTheQuantitiesButNoValue` | ✅ auto | ✅ main |
| 4e | Sans session, coût inconnu | — | `null` | `PurchaseCostSerializerTest` | ✅ auto | — |
| 4f | Écrans de la vendeuse | Stocks, fiche article | ni colonne « Valeur » ni coût | `stock-page.spec.ts`, `article-detail-page.spec.ts` | ✅ auto | ✅ main |

## Retouches après la revue des écrans

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | Clôture | 1366 px puis 390 px | contrôle, comptage et verrouillage à gauche, caisse à droite ; une colonne sur téléphone | — (à la main) | — | ✅ main |
| 5b | Entrée de menu allumée | Commissions calculées | une seule entrée allumée | `menu.spec.ts` | ☐ | ✅ main |
| 5c | Livraisons | 1366 px, 390 px | « Nouvelle commande » dans l'en-tête, avant les filtres | — (à la main) | — | ✅ main |
| 5e | Bandeau d'accueil | administrateur, vendeuse ; clair et sombre | orange de la marque, feuilles et salutation, comme avant SYS-13 | `dashboard-overview.spec.ts` | ☐ | ✅ main |
| 5d | Boutons d'export | Rapports, Dépenses, Commissions | « Excel » et « PDF » | — (à la main) | — | ✅ main |

## Sécurité et erreurs

- 401 et 403 inchangés : `StockSecurityIT`, `ArticleSecurityIT`, `SupplierReceiptIT`.
- Coût glissé par une vendeuse dans une réception : ignoré (cas 4c).

## Résultat de l'exécution

- À la main le 23/12/2026, sur une base de démonstration : cas ✅ main ci-dessus.
- CI du 23/12/2026 : 1 176 tests d'interface et 1 203 tests d'intégration verts. Les cas 5b et 5e sont à lancer en CI.
