# Scénario de test — VTE-19 · Caisse : quantités au kilo et ticket gardé

Statut : tests automatiques passés en CI le 29/12/2026 (PR #378) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte ; Savon coco à la pièce ; Beurre au poids, 32 000 Ar le kilo, 5,5 kg en stock.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Au kilo | « 1,5 », « 0.25 » | 1,5 et 0,25 | `pos-ticket.spec.ts` « au kilo, « %s » donne %d » | ✅ | ✅ main |
| 1b | Unité envoyée | savon, huile | à la pièce, au litre | `SaleIT.getForm_seller_returnsChannelsWithTheirLocationSellersAndSellableArticlesWithStock`, `pos-mapping.spec.ts` | ✅ | ✅ main |
| 2 | À la pièce | « 1,5 » | reste à 1, message | `pos-ticket.spec.ts` « à la pièce, « 1,5 » ne devient pas 15 : la quantité reste et l’écran dit pourquoi » | ✅ | ✅ main |
| 2b | Vide, zéro, lettres | « », 0, abc | quantité inchangée | `pos-ticket.spec.ts` « garde la quantité quand la saisie est « %s » » | ✅ | — |
| 3 | Stock | 12 pour 9,5 kg | 9,5 et message | `pos-ticket.spec.ts` « au kilo, « %s » donne %d » | ✅ | — |
| 3b | Moins d’un kilo | 0,75 kg | 0,75 au premier appui, puis refus | `pos-ticket.spec.ts` « au kilo, « + » et le catalogue prennent ce qui reste sous 1 kg » | ✅ | — |
| 4 | Quitter | ticket commencé, puis Factures | gardé, message | `pos-page-hold.spec.ts` « quitter la caisse garde le ticket commencé et son paiement partagé (VTE-19) » | ✅ | ✅ main |
| 4b | Recharger, ticket vide | F5 | gardé une fois ; rien si vide | `pos-page-hold.spec.ts` « recharger la page garde le ticket une seule fois ; un ticket vide ne laisse rien » | ✅ | ✅ main |
| 5 | Pendant l’envoi | vente partie | rien n’est gardé | `pos-page-hold.spec.ts` « quitter pendant l’envoi ne garde rien : la vente partie ne sera pas refaite » | ✅ | — |
| 6 | Paiement partagé | MVola 10 000 | retrouvé | `pos-page-resume.spec.ts` « reprend le paiement partagé tel qu’il était saisi (VTE-19) » | ✅ | — |
| 6b | Quantité pesée reprise | 1,5 pour 1,25 kg | 1,25 | `held-ticket.spec.ts` « garde une quantité au kilo, dans la limite du stock (VTE-19) » | ✅ | ✅ main |
| 7 | Rangées | 1366 et 390 px | 3 et 2 articles | — | — | ✅ main |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Vente VTE-0090 : 1,5 kg à 32 000 et
  1 savon à 10 000, soit 58 000 Ar, enregistrée. Ticket retrouvé après un changement d'écran et après F5.
  Affichage contrôlé à 1366 et 390 px.
- Tests automatiques : passés en CI le 29/12/2026 (PR #378).

## Anomalies

- Aucune.
