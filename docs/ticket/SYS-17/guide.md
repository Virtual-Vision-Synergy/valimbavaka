# Guide d'intégration — SYS-17 · Aucune vente perdue pendant une coupure

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Tant que le serveur ne répond pas, une saisie attend. « À traiter » veut dire qu'il a répondu sans l'enregistrer. Les
règles et leurs raisons sont dans l'[ADR 0001](../../adr/0001-synchronisation-hors-ligne.md).

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `OutboxService.submit(…, summary)` | `core/offline/outbox-service.ts` | `EntrySummary` facultatif : libellés des articles et montant montrés pendant l'attente |
| `OutboxStore.unrecordedCount` | `core/offline/outbox-store.ts` | saisies du poste, tous comptes, sans les traces d'abandon |
| `OutboxService.fromOthers`, `lastRefusal`, `sendNow`, `canDiscard` | `core/offline/outbox-service.ts` | page Synchronisation et bandeau |
| `X-Entered-At`, `X-Late-Entry: accepted` | au rejeu seulement | contrôlés par `LateEntryInterceptor` (`feature/day/config`) |
| 409 `LATE_ENTRY` | `LateEntryException` | rien n'est enregistré, la clé d'idempotence est libérée |
| `POST /api/v1/sync/discards` | `feature/sync` | 204, permission `sync.discard` (tous les rôles), ligne `SYNC_ENTRY` au journal |
| `vvs.auth.refresh-grace` | `AuthProperties` | 30 s par défaut |
| `SERVER_ON_DEVICE` | `core/offline/connectivity-service.ts` | à fournir à `false` dans un test qui coupe le réseau par événement |

Données : `refresh_tokens.rotated_at` et la permission `sync.discard`, migration `2026_12_24-70`.

## Ajouter une écriture

- La classer dans `SYNC_ORDER_RULES`, lui donner un nom dans `entry-description.ts` et `sync.kind.*`.
- Si elle compte sur la journée en cours, ajouter son adresse à `LateEntryWebConfig`.
- Si le corps n'a que des identifiants, passer `summary` à `submit`.

## Points d'attention

- **Caisse** : elle ne passe pas encore `summary`. Sans lui, la page lit les noms au serveur ; pendant la coupure elle
  affiche seulement le nombre d'articles.
- **Serveur tué pendant une vente** : la clé reste réservée, l'envoi reçoit `REQUEST_IN_PROGRESS`. Après 5 essais la
  saisie est à traiter, avec la consigne de vérifier si elle est déjà enregistrée.
- **Horloge du poste** : une date future est traitée comme une saisie du jour ; une date passée demande un accord.
- **Droits** : le contrôle de l'heure passe avant celui des permissions ; il ne révèle que l'état de la journée.
- **Fenêtre de 30 s** : un jeton volé et utilisé dans ce délai est accepté, sauf si la session a été fermée.
