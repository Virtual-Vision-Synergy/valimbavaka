# Guide d'intégration — JR-08 · Clôture : corriger le stock selon le comptage du soir

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Fonctionnement

- `DayClosingLockServiceImpl.lock` calcule « compté − stock du système » pour chaque ligne ; `ClosingStockCorrector`
  écrit les mouvements non nuls, dans la même transaction que le verrouillage.
- Mouvement : type `INVENTORY`, `reference_id` = identifiant de la journée. L'article l'affiche comme « Inventaire ».
- `StockDayLedgerService.getMovementTotalsOf(referenceId)` relit ces mouvements : la clôture de la même journée les
  retire de « Reçu » et du théorique, pour continuer à montrer l'écart compté.
- Journal : la ligne de clôture se termine par « stock corrigé pour N ligne(s) », et chaque mouvement a sa ligne.

## Points d'attention

- Journée oubliée : aucune correction. Le stock a pu être vendu, reçu ou inventorié depuis ; la clôture du jour ou un
  inventaire s'en charge.
- Une vente entre le comptage et le verrouillage fausse le comptage. S'il apparaît un écart sans motif, le serveur
  refuse ; sinon la confirmation rappelle de recompter.
- Aucune migration, aucune route et aucun droit modifiés.
