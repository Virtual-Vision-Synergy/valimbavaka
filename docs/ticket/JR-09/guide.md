# Guide d'intégration — JR-09 · Clôture : compter à l'aveugle et vérifier les écarts

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## API

| Méthode et route | Droit | Rôle |
|---|---|---|
| `GET /api/v1/days/closing` et `/cash` | `days.close` | l'attendu vaut `null` tant que la vendeuse compte à l'aveugle ; `status` dit quoi faire |
| `PUT /api/v1/days/closing/counts` et `/cash` | `days.close` | `note` ajoutée ; un écart sans motif est accepté, il bloque seulement le verrouillage |
| `GET /api/v1/days/closing/gaps` | `days.review-gaps` | page d'écarts, filtres `status`, `from`, `to` |
| `PUT /api/v1/days/closing/gaps/{id}/review` | `days.review-gaps` | motif retenu et note |

- Migration : `2026_12_24-10-changelog.sql` (droit `days.review-gaps`, colonnes de comptage, table `closing_gaps`).

## Fonctionnement

- États d'un comptage : `ClosingCountStatus` côté serveur, `needsCount` et `ClosingRowState` côté écran.
- `ClosingAuthor` dit si l'utilisateur compte à l'aveugle ; `ClosingGapReason.isForSeller` liste ses motifs.
- `ClosingGapRecorder` écrit un écart par ligne au verrouillage ; `ClosingGapPresenter` ajoute les pistes (vente oubliée,
  articles confondus) à la lecture.
- Écran : `closing-state.ts` et `closing-cash-state.ts` tiennent les saisies, `closing-hint.ts` la prochaine chose à faire,
  `closing-count-table` le tableau. Seules les lignes saisies depuis le dernier enregistrement partent.
- La cloche signale les écarts à vérifier (`gapNotifications`).

## Points d'attention

- Toutes les écritures portent la date de la journée affichée : un écran resté ouvert après minuit ne vise pas le lendemain.
- Un comptage enregistré avant la mise à jour garde son ancien motif ; un écart sans note reste à expliquer.
- Les journées verrouillées avant cette version n'ont pas d'écarts à vérifier : l'export de clôture les montre.
- Une vendeuse peut déduire l'attendu de la page Stocks. L'aveugle évite de recopier un chiffre, il ne le cache pas.
