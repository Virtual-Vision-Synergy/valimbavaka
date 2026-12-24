# Guide d'intégration — JR-11 · Clôture : tout afficher aux vendeuses, motifs limités

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change dans l'API

| Route | Changement |
|---|---|
| `GET /api/v1/days/closing` | quantités toujours présentes ; `seenGap` et l'état `RECOUNT` n'existent plus |
| `GET /api/v1/days/closing/cash` | `expected`, `gap`, `salesTotal`, `netTotal` donnés à tous ; `seenGap` retiré |
| `PUT /api/v1/days/closing/counts` | 422 si une vendeuse envoie un motif qui ne va pas avec l'écart |
| `GET /api/v1/days/payments` | `cashHidden` retiré, montants toujours présents |

## Où regarder

- Motifs d'une vendeuse : `ClosingGapReason.isForSeller`, appelé par `DayClosingCountServiceImpl.requireSellerReason` ; à
  l'écran, `ClosingState.reasonsFor`.
- `CountAuthor.reviewer` (droit `days.review-gaps`) : tous les motifs, et ses propres écarts sont déjà vérifiés.
- Quantité proposée : `openText` dans `closing-state.ts`. Vide pour un comptage périmé ou un stock négatif.

## Base de données

- Aucune migration. `confirmed` et `seen_gap` de `day_closing_counts` et `day_closing_cash` ne sont plus lues ni écrites.
  Elles restent pour pouvoir revenir à la v1.6.0.
- `closing_gaps.seen_gap` garde les écarts notés le 24/12/2026 et reste affiché.

## Points d'attention

- La quantité étant proposée, enregistrer sans compter donne une journée « juste ». Un comptage surprise par
  l'administrateur (inventaire) reste le seul contrôle.
- « Autre » choisi pour un article manquant avec la v1.6.0 est à remplacer si la journée n'est pas encore verrouillée.
