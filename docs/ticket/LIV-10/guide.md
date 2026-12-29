# Guide d'intégration — LIV-10 · Tournée : arrêt au choix et compteurs justes

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- Tournée du livreur : chaque arrêt de « Ensuite » a un bouton « Faire maintenant ».
- Aucune route ni aucun champ nouveau, aucune migration. Les compteurs de `GET /api/v1/days/closing/checklist`,
  `GET /api/v1/days/live` et `GET /api/v1/dashboard` comprennent les retards.

## Où regarder

- Arrêt choisi : `DriverRoundPage.choose`, `next`, `later`.
- Argent encaissé : `isCollected` (`delivery-mapping.ts`), partagé par la tournée et la page Livraisons.
- Compteurs : `DeliveryDayService.countByStatus`, `DeliveryOrderRepository.countByStatus`.

## Points d'attention

- `DeliveryOrderRepository.countByStatus` et `findRound` ont la même condition : changer l'une impose de changer l'autre,
  sinon la clôture et la page Livraisons ne donnent plus le même nombre.
- Une commande en retard livrée aujourd'hui compte dans la journée d'aujourd'hui.
- Pour un total d'argent, utiliser `isCollected`, pas le seul statut « Livrée ».
