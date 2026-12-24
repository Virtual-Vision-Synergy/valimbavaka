# Guide d'intégration — JNL-04 · Journal à l'heure de Madagascar

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

- `JournalServiceImpl.BUSINESS_ZONE` borne le jour demandé : de 21:00 UTC la veille à 21:00 UTC.
- `GET /api/v1/journal?date=` garde sa forme ; `date` est maintenant un jour de Madagascar.
- `JournalListPage` affiche les heures avec le décalage `+0300` (Madagascar n'a pas d'heure d'été) et part de
  `businessToday()`. Les mouvements de la fiche article suivent la même règle.
- Dans une description du journal, formater les dates en JJ/MM/AAAA et les instants à l'heure de Madagascar.
- `occurredAt` reste un instant UTC dans l'API.
