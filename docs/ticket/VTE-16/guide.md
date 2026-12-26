# Guide d'intégration — VTE-16 · Une vente ne s'enregistre plus deux fois

Statut : écrit le 26/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- Serveur : rien. La clé `Idempotency-Key` (180 jours) reconnaît déjà un renvoi.
- `OutboxService.submit` garde la saisie avant l'envoi direct (`OutboxStore.hold`) et l'efface à la réponse
  (`release`). Rien à faire dans les écrans.
- `OutboxEntry.sending` : la page a été fermée avant la réponse. `OutboxService.recovered` : cette saisie vient d'être
  enregistrée ; `forgetRecovered` efface l'annonce.

## Où regarder

- File : `core/offline/outbox-service.ts` (`sendDirect`), `outbox-store.ts`, `outbox-entry.ts`.
- Messages : `pos-recovered` sur la caisse, `sync-status.ts` ailleurs.
- `PosService.record` prend un résumé lisible (`saleSummary`) : la page Synchronisation montre articles et montant.

## Points d'attention

- Une saisie en cours d'envoi n'est pas comptée « en attente » dans la page qui l'envoie.
- Un écran qui se désabonne de `submit` avant la réponse n'annule pas la saisie : la file la renvoie avec la même clé.
- Ouvrir un second onglet pendant un envoi le fait repartir aussi de là. Le serveur n'enregistre toujours qu'une fois,
  mais un refus peut alors apparaître « à traiter » dans le second onglet.
- Un nouvel appel d'écriture doit passer par `submit` pour être protégé. La création d'un compte et le changement de
  mot de passe n'y passent pas, pour ne pas garder un mot de passe sur le poste.
