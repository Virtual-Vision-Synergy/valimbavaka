# Scénario de test — SYS-21 · Liens faciles à toucher et titres dans l'ordre

Statut : tests automatiques passés en CI le 29/12/2026 (PR #388) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Téléphone de 390 px, compte administrateur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Taille des liens | 24 écrans | 24 px au moins, hors liens dans une phrase | — | — | ✅ main |
| 2 | Ordre des titres | 24 écrans | aucun saut | — | — | ✅ main |
| 3 | Cartes de promotion | liste | titres lus dans l'ordre du serveur | `promotion-list-page.spec.ts` | ✅ | — |
| 4 | Débordement | 24 écrans à 390 px | aucun défilement de côté | — | — | ✅ main |

## Résultat de l'exécution

- 29/12/2026, à la main : mesure automatique de 24 écrans à 390 px sur l'application réelle.
- Tests automatiques : passés en CI le 29/12/2026 (PR #388).

## Anomalies

- Aucune.
