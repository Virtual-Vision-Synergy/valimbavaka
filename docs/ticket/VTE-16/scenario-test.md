# Scénario de test — VTE-16 · Une vente ne s'enregistre plus deux fois

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Vente normale | 7 000 Ar | rien ne reste sur le poste, pas « en attente » | `outbox-reload.spec.ts` « should keep the entry on the device while it is sent » | ✅ | ✅ main |
| 2 | Rechargement, vente déjà au serveur | réponse perdue, F5 | même clé, une seule vente, son numéro affiché | `outbox-reload.spec.ts` « should send the same entry again with the same key » | ✅ | ✅ main |
| 3 | Rechargement, vente jamais arrivée | demande perdue, F5, 390 px | enregistrée une fois au renvoi | même test | ✅ | ✅ main |
| 4 | Refus direct | 422 | erreur affichée, rien de gardé | `outbox-reload.spec.ts` « should keep nothing once the server refused » | ✅ | — |
| 5 | Refus après rechargement | stock insuffisant | « 1 saisie à traiter », aucune annonce d'enregistrement | `outbox-reload.spec.ts` « should leave the entry to the person » | ✅ | ✅ main |
| 6 | Écran quitté pendant l'envoi | désabonnement | renvoyée avec la même clé | `outbox-reload.spec.ts` « when the screen stops waiting » | ✅ | — |
| 7 | Stockage indisponible | poste plein | la vente part quand même | `outbox-reload.spec.ts` « should still send when the device cannot keep » | ✅ | — |
| 8 | Message de la caisse | 36 000 Ar, VTE-0037 | en cours, puis numéro ; stock relu ; se ferme | `pos-recovered.spec.ts` | ✅ | ✅ main |
| 9 | Vente hors ligne ordinaire | réseau coupé | pas de message de vente interrompue | `pos-recovered.spec.ts` « ne dit rien d'une vente hors ligne ordinaire » | ✅ | — |
| 10 | Autre page que la caisse | F5 puis « Ventes » | message bref, une seule fois | `sync-status.spec.ts` « should tell or not about » | ✅ | ✅ main |
| 11 | Résumé de la vente | 2 × article | articles et montant en clair | `finished-sale.spec.ts` « décrit la vente en clair » | ✅ | — |

## Résultat de l'exécution

- À la main, le 26/12/2026 : application réelle et PostgreSQL 16, deux comptes vendeuse. Neuf ventes tentées, dont sept
  interrompues : huit enregistrées une seule fois (VTE-0036 à VTE-0043), la neuvième refusée exprès et restée à traiter.
- Tests automatiques : passés dans la CI de la PR 345, le 26/12/2026.
