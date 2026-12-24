# Guide d'intégration — SRV-05 · Prestations encaissées et retours de shooting partiels

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Une prestation a un moyen de paiement et un statut. La clôture lit son argent par `ServicePaymentService`. Un retour de
shooting se fait article par article, en une ou plusieurs fois.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `ServiceRecordWDto.paymentMethod` | `POST /api/v1/service-records` | facultatif : absent = `CASH` ; 409 si la journée n'est pas ouverte |
| `ServiceRecordRDto.paymentMethod`, `status`, `aboveRecipe`, `cancelReason`, `cancelledAt` | lectures | `paymentMethod` vide = « non saisi » |
| `ServiceRecordProductRDto.recipeQuantity`, `aboveRecipe` | lectures | 0 = hors recette, vide = inconnue |
| `POST /api/v1/service-records/{id}/cancellation` | `service-records.cancel` | administrateur ; motif de 200 caractères ; 404, 409, 422 |
| `GET /api/v1/service-records?date=` | `services.read` | un jour, annulées comprises ; sans `date`, tous les jours |
| `POST /api/v1/shootings/{id}/return` | `shootings.return` | `ShootingReturnWDto` ; sans corps, tout ce qui reste dehors est rendu |
| `ShootingItemRDto.returnedQuantity`, `brokenQuantity`, `lostQuantity` | lectures | ce qui manque est encore dehors |

- Données : migration `2026_12_24-50`. Une sortie déjà réintégrée est reprise comme rendue en entier.
- Argent du jour : `ServicePaymentService.getPaymentTotals`, lu par `ClosingCashReader`.
- Écrans : `service-day-panel`, `service-cancel-dialog`, `shooting-return-dialog`.

## Points d'attention

- **Annulées** : `ServiceRecordService.getPerformedBetween` ne les rend plus (suivi du jour, clôture). Les listes paginées
  les gardent, avec leur statut.
- **Consommation salon** : `getSalonConsumption` retire ce que les annulations de la période ont remis au stock ; elle
  reste égale aux mouvements « salon ».
- **Cassé et perdu** : aucun second mouvement. La sortie `SHOOTING` les a déjà retirés du stock ; la raison est sur la
  ligne de la sortie et dans le journal.
- **Statut d'une sortie** : elle reste `OUT` tant qu'une quantité est dehors. La valeur immobilisée ne compte que le reste.
- **Pièces** : `ArticleUnit.requireValid`, à la sortie et au retour. Une sortie d'une demi-pièce saisie avant cette règle
  peut encore être rendue.
- **Hors ligne** : une prestation en attente est refusée si la journée est clôturée avant son envoi. L'annulation ne
  passe pas par la file : l'administrateur a la réponse tout de suite.
- **Journée jamais ouverte** : une ancienne prestation saisie ce jour-là ne peut pas être annulée.
