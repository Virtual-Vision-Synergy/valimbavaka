# Guide d'intégration — PRD-06 · Reporter le coût d'un lot sur la fiche du produit

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `GET /api/v1/production/batches/{id}/cost` donne en plus `outputArticleCost` (coût de la fiche, caché aux vendeuses) et
  `latest` (dernier lot terminé de ce produit). Aucune migration.
- La mise à jour passe par `PATCH /api/v1/articles/{id}/cost`, inchangé depuis STK-07 (`articles.update`, tracé).

## Où regarder

- Serveur : `ProductionCostServiceImpl.isLatest`.
- Écran : `lot-cost-offer` (la règle est dans `offeredCost`), affiché par `production-lot-page` et `lot-list`.

## Points d'attention

- Le coût proposé est arrondi à l'ariary : un écart plus petit ne propose rien.
- Un lot annulé n'a plus de date de fin : le lot d'avant redevient le dernier. Annuler un lot ne remet pas l'ancien coût
  sur la fiche.
- Une vente enregistrée sans aucun coût prend celui de la fiche dès qu'elle en a un.
