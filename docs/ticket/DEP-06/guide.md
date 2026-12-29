# Guide d'intégration — DEP-06 · Décaissement et clôture : écran à jour, lisible au téléphone

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #380) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `ClosingPreparationForm.refused` | `features/day/components/closing-preparation-form` | le parent relit la caisse |
| `WithdrawalForm.refused` | `features/withdrawals/components/withdrawal-form` | idem, clôture et page Décaissements |
| `WithdrawalRDto.confirmedAt` | API existante | affiché, contrat inchangé |

## Points d'attention

- Tout nouvel endroit qui utilise ces deux formulaires doit écouter `refused`.
- Un décaissement direct n'a pas de date de réception : la ligne n'apparaît pas.
