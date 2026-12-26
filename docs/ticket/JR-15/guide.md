# Guide d'intégration — JR-15 · Clôturer d'abord la journée restée ouverte

Statut : écrit le 26/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `POST /api/v1/days/closing/lock` et `POST /api/v1/days/closing/cash/preparations` : 409 `CONFLICT` si une journée plus
  ancienne est à clôturer.
- `GET /api/v1/days/closing/checklist` : `blockingDate`, la journée à clôturer avant celle demandée, sinon `null`.
- `GET /api/v1/days/opening` : `unclosedDay`, la même date pour aujourd'hui.
- Aucune migration.

## Où regarder

- Serveur : `BusinessDayService.lockDayToClose` et `findBlockingDate`, `BusinessDayRepository.findBlockingDate`.
- Écran : `day-close-page.ts` (`blockedBy`), `closing-day-notice.ts` (`target`), `closing-hint.ts`,
  `day-open-page.html`.

## Points d'attention

- `lockOpenDay` ne vérifie pas les journées plus anciennes : il sert aux comptages et aux annulations. Pour ce qui
  termine une journée, prendre `lockDayToClose`.
- `forgottenDate` signale, `blockingDate` bloque : les deux diffèrent quand une journée plus récente est déjà clôturée.
- Dans les tests d'intégration qui verrouillent, appeler `StockApiTestSupport.closeTheOlderDays` avant : d'autres
  classes rouvrent toutes les journées de la base partagée.
