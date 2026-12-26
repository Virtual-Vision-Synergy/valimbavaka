# Guide d'intégration — DEP-05 · Corriger un montant reçu mal tapé

Statut : écrit le 26/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `POST /api/v1/withdrawals/{id}/correction` : `received` et `reason` (200 caractères au plus), permission
  `withdrawals.confirm`. Rend le décaissement corrigé.
- 404 inconnu ; 409 pas encore confirmé, annulé ou saisi directement ; 422 montant ou motif invalide, ou même montant.
- Aucune migration.

## Où regarder

- Règle : `Withdrawal.correctReceived`, `WithdrawalStatus.ensureCanCorrect`.
- Service : `WithdrawalPreparationServiceImpl.correct` (ligne verrouillée, journal).
- Écart : port `HandOverGapRecorder.correct`, implémenté par `ClosingHandOverGaps`, puis `ClosingGap.correctReceived`.
- Écran : `withdrawal-correct-dialog`, ouvert depuis `withdrawals-page`.

## Points d'attention

- Aucune caisse n'utilise le montant reçu d'une remise préparée : l'argent est sorti à la clôture, pour le montant
  préparé. Le total des décaissements et les fichiers, eux, suivent le montant corrigé.
- Un écart déjà vérifié repasse « à vérifier » : la décision portait sur un autre montant. L'ancienne décision reste
  dans le journal.
- `ClosingGap.counted` et `valueAmount` peuvent maintenant changer, par cette seule méthode.
- La correction demande le réseau : elle ne passe pas par la file hors ligne.
