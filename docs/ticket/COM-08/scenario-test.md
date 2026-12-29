# Scénario de test — COM-08 · Commissions à récupérer après une annulation

Statut : tests automatiques passés en CI le 28/12/2026 (PR #372) · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte ; une vendeuse payée à la commission ; deux ventes à 400 Ar de commission.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Validée, puis avoir | VTE-0047, 400 Ar | dans la liste, 400 Ar | `CommissionValidationIT.cancel_saleWithAValidatedCommission_commissionIsCancelledKeepsItsDateAndJournalSaysSo` | ✅ | ✅ main |
| 1b | Total | 1 600 et 900 | 2 500 Ar | `commission-recovery.spec.ts` « montre la vente, la vendeuse, le montant et le total à récupérer » | ✅ | ✅ main |
| 2 | Tout mois, tout statut | annulée de janvier ; calculée ; validée ; annulée sans validation ; 0 Ar | seule la première | `CommissionRecoveryIT.getToRecover_everyStatus_listsOnlyTheValidatedThenCancelledOfAnyMonth` | ✅ | — |
| 3 | Réglée | VTE-0047 | quitte la liste, ligne au journal | `CommissionRecoveryIT.settle_commissionToRecover_leavesTheListAndIsJournaled`, `CommissionRecoveryServiceImplTest.settle_validatedThenCancelled_keepsTheDateAndJournals` | ✅ | ✅ main |
| 3b | Confirmation | clic, puis « Marquer comme réglée » | rien n'est envoyé avant | `commission-recovery.spec.ts` « ne règle rien avant la confirmation, puis relit la liste » | ✅ | ✅ main |
| 4 | Doublon, pas à récupérer, inconnue | deux fois la même | 409, 409, 404 | `CommissionRecoveryIT.settle_twiceOrNotToRecoverOrUnknown_returns409Or404`, `CommissionRecoveryServiceImplTest` | ✅ | — |
| 4b | Refus du serveur | 409 | la raison est affichée | `commission-recovery.spec.ts` « dit pourquoi le serveur a refusé » | ✅ | — |
| 5 | Rien à récupérer | liste vide | rien à l'écran | `commission-recovery.spec.ts` « n'affiche rien sans commission à récupérer » | ✅ | ✅ main |
| 5b | Liste non chargée | réseau coupé | message et « Réessayer » | `commission-recovery.spec.ts` « prévient quand la liste ne se charge pas » | ✅ | — |
| 6 | Droits | sans jeton, vendeuse, livreur | 401, 403, 403 ; rien n'est réglé | `CommissionRecoveryIT.recovery_withoutTokenOrNotAdministrator_returns401Or403AndSettlesNothing` | ✅ | ✅ main |
| 7 | Téléphone | 390 px | cartes lisibles, rien ne déborde | — | — | ✅ main |

## Résultat de l'exécution

- 28/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Deux commissions de 400 Ar
  validées, deux avoirs : 800 Ar à récupérer ; une réglée, 400 Ar ; la seconde réglée, le bloc disparaît.
- Tests automatiques : passés en CI le 28/12/2026 (PR #372).

## Anomalies

- Aucune ouverte.
