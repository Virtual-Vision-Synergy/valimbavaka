# Guide d'intégration — JR-12 · Fond de caisse gardé et reste à remettre au chef

Statut : écrit le 24/12/2026, tests automatiques verts en CI (PR #331) · [description](description.md) · [scénario](scenario-test.md)

## API

- `PUT /api/v1/days/closing/cash` : `floatLeft` facultatif par emplacement ; absent, tout reste dans la caisse. Plus grand
  que `counted` ou négatif : 422.
- `GET /api/v1/days/closing/cash` : `cashReceived` (ventes et prestations en espèces), `floatLeft`, `toHandOver`, et
  `carriedOver`, la part de `openingFloat` que la veille n'avait pas encore remise.
- Migration `2026_12_24-97-changelog.sql` : colonne `day_closing_cash.to_hand_over_amount`, 0 pour les journées passées.

## Où regarder

- Serveur : `DayClosingCash.settle` retire du compté l'argent remis depuis le comptage ; appelé à la lecture, à
  l'enregistrement et au verrouillage. `DayClosingCash.leftForTheNextDay` donne l'argent du lendemain.
- Écran : `ClosingCashState` ; `settled` applique la même règle aux montants tapés, pas encore enregistrés.

## Points d'attention

- Le verrouillage n'est pas bloqué par un reste à remettre : une vendeuse ne peut pas saisir le décaissement (DEP-03).
- Un comptage déjà trop court du montant remis a été fait après le départ de l'argent : on demande de recompter.
