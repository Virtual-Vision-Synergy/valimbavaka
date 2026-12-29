# Scénario de test — PRO-05 · Promotion pour les commandes à livrer

Statut : tests automatiques passés en CI le 29/12/2026 (PR #377) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un compte administrateur ; les quatre canaux du référentiel.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Quatre canaux | formulaire neuf | Boutique et Facebook cochés, Livraison décochée | — | — | ✅ main |
| 2 | Livraison seule | canal Livraison | son identifiant part au serveur | `promotion-request.spec.ts` « envoie le canal des commandes à livrer (PRO-05) » | ✅ | ✅ main |
| 2b | Aucun canal | tout décoché | message, rien n’est envoyé | inchangé (PRO-01) | — | — |
| 3 | Caisse | promotion Livraison seule | ignorée à la caisse | `pos-mapping.spec.ts` « traduit les canaux des promotions en canaux du poste et écarte ceux que le poste ne vend pas » | ✅ | — |
| 4 | Journal | écart de clôture vérifié | « Écart à vérifier », aucun code brut | — | — | ✅ main |
| 5 | Droits | vendeuse | 401, 403 inchangés | tests de PRO-01 | ✅ | — |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Promotion « Livraison test »
  enregistrée sur le seul canal Livraison ; page du journal sans code brut.
- Tests automatiques : passés en CI le 29/12/2026 (PR #377).

## Anomalies

- Aucune.
