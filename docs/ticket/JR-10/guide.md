# Guide d'intégration — JR-10 · Journée clôturée intouchable, demi-pièces et messages lisibles

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Journée clôturée

- `CountedStockGuard.requireStillOpen(emplacements, conseil)` : port défini par `feature/stock`, implémenté par
  `feature/day` (`CountedStockGuardImpl`), car la journée dépend déjà du stock. `conseil` termine le message d'erreur.
- À appeler avant tout nouveau **geste choisi** qui bouge un stock, au début de la transaction : il verrouille la
  journée en lecture, un verrouillage en cours attend. Un retour physique ne l'appelle pas.
- `TransferService.record` n'est pas gardé : l'ouverture du matin et les retours de livraison passent par lui. Seuls
  `createTransfer` et `recordReturn` le sont.
- `DayClosingServiceImpl.endOfReading` : une journée close se lit jusqu'à l'heure du verrouillage, minuit au plus tard.

## Quantités et textes

- `ArticleRDto.requireValidQuantity` est appelé par `ServiceRecordPolicy` et `ConsumedProductChecker`. Le shooting
  l'avait déjà (STK-07).
- `FrenchNumbers` (`shared/text`) : `ariary`, `amount`, `number`. À utiliser dans tout message ou texte de journal, à la
  place de `toPlainString()`. Le séparateur de milliers est une espace simple, pour que la recherche du journal marche.
- `UserChanges` compare la fiche avant et après. Les anciennes lignes du journal ne sont pas réécrites.

## Livraisons

- `DeliveryOrderRDto.saleCancelled` et `DeliveryOrderLineRDto.articleName` sont ajoutés par `DeliveryOrderAssembler`, en
  une lecture par page. Le nom est celui de la fiche article d'aujourd'hui.
- Écran : composant `vvs-delivery-articles`, libellé choisi par `paidKey`.

## Points d'attention

- Une recette enregistrée avec une demi-pièce avant ce ticket fait refuser la prestation : corriger la recette, ou
  passer l'article en litre ou en kilogramme.
- Un transfert saisi hors ligne et renvoyé après la clôture est refusé : il attend dans la liste à traiter.
- Les textes de la clôture elle-même (`ClosingCashFreezer`, `DayClosingLockServiceImpl`) gardent l'ancien format : ils
  sont repris par JR-09.
- Aucune migration, aucune route et aucun droit modifiés. Les textes malgaches sont à faire relire.
