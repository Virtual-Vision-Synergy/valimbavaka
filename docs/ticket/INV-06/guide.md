# Guide d'intégration — INV-06 · Un inventaire s'ouvre le jour du comptage

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `POST /api/v1/inventories` : `countDate` reste obligatoire et doit être le jour même (fuseau `Indian/Antananarivo`),
  sinon 422. Aucune migration.

## Où regarder

- Serveur : `InventoryOpeningPolicy.checkCountDate`.
- Écran : `inventory-open-page`, textes `inventory.open.hold`. La date envoyée est lue au moment de l'envoi.

## Points d'attention

- Une ouverture faite hors ligne et envoyée le lendemain est refusée, comme avant : le stock compté n'est plus le même.
- Si l'horloge du poste est fausse, le message donne la date du serveur.
- Dans les tests, ouvrir les sessions avec la date du jour à Tananarive.
