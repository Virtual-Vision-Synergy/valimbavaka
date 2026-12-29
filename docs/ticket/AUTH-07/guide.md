# Guide d'intégration — AUTH-07 · Sessions, renvois hors ligne et suivi des livraisons

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #385) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `request_key` | migration `2026_12_29-01` | colonne facultative et index unique sur quatre tables |
| `Idempotency-Key` | dépenses, réceptions, décaissements, prestations | en-tête existant, désormais gardé avec l'enregistrement |
| `feed[].late` | `GET /api/v1/days/live` | commande d'un jour passé encore à livrer |
| `exportFailure` | `shared/data-access/export-service.ts` | message d'un export refusé |

## Points d'attention

- Une nouvelle création envoyée hors ligne doit garder sa clé de la même façon.
- Transferts, retours, commandes et production n'ont pas encore cette clé : le doublon n'y est possible que si le serveur s'arrête à l'instant de l'enregistrement.
