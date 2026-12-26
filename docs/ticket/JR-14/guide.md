# Guide d'intégration — JR-14 · Fond de caisse gardé à la clôture

Statut : écrit le 26/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `GET /api/v1/days/closing/cash` : chaque caisse porte `suggestedFloat`, le fond gardé au dernier comptage d'une autre
  journée où de l'argent a été préparé ou restait à remettre. `null` si ce n'est jamais arrivé.
- `POST /api/v1/days/closing/cash/preparations` : inchangé, l'écran envoie compté − fond gardé.
- Aucune migration.

## Où regarder

- Serveur : `DayClosingCashRepository.findLastWithCashPutAside`, `ClosingCashReader.movements`.
- Écran : `closing-float.ts` (calcul du fond, lecture d'un montant), `closing-cash-state.ts` (`floatMissing`,
  `unprepared`, `ready`), `closing-hint.ts`, `closing-cash-card.html`, `closing-preparation-form.html`.

## Points d'attention

- Le fond tapé n'est enregistré qu'avec la préparation. Si l'écran est rechargé avant le verrouillage, le champ propose
  de nouveau le fond habituel.
- Un soir où tout reste dans la caisse ne change pas le fond proposé les jours suivants.
- `toAmount` est dans `closing-float.ts` ; les formulaires de dépense et de décaissement s'en servent.
