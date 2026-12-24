# Guide d'intégration — JR-13 · Écart de stock exact et écrans vérifiés un par un

Statut : écrit le 24/12/2026, tests automatiques verts en CI (PR #333) · [description](description.md) · [scénario](scenario-test.md)

## API

- `GET /api/v1/dashboard` : `stockGap` porte aussi `missing` (≤ 0) et `surplus` (≥ 0) ; `units` reste leur somme.
- `GET /api/v1/days/closing` : chaque ligne porte `countedGap`, l'écart mesuré au comptage, `null` tant qu'elle n'est pas
  comptée.
- Aucune migration.

## Où regarder

- Serveur : `DayClosingCount.gap`, `DashboardServiceImpl.toRDto`, `FrenchNumbers` pour les montants du journal.
- Écran : `dashboard-kpis.ts` (`stockGapValue`), `closing-cash-card.html`, couleurs dans `tokens.css` et
  `dark-theme.css`.

## Points d'attention

- Pour un écart après comptage, lire `countedGap`, jamais `counted − theoretical` : le théorique bouge à chaque vente.
- `--gris-moyen` et `--danger-dark` (sombre) sont au plus près de 4,5:1 : ne pas les éclaircir ou les assombrir sans
  refaire le calcul.
