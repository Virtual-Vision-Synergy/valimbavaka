# Guide d'intégration — COM-08 · Commissions à récupérer après une annulation

Statut : écrit le 28/12/2026, tests automatiques passés en CI (PR #372) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Droit | Remarque |
|---|---|---|
| `GET /api/v1/commissions/to-recover` | `commissions.read-all` | page de `CommissionRDto`, par vendeuse puis par date |
| `POST /api/v1/commissions/{id}/settlement` | `commissions.validate` | 404 inconnue ; 409 pas à récupérer ou déjà réglée |

- Règle : `Commission.isToRecover` (annulée, déjà validée, pas réglée). La requête `CommissionRepository.searchToRecover`
  la reprend et écarte les montants nuls.
- Colonne `commissions.settled_at`, migration `2026_12_28-99`.
- Écran : composant `CommissionRecovery`, affiché par `CommissionListPage`.

## Points d'attention

- Les commissions validées puis annulées avant cette version apparaissent aussi : leur date de validation était gardée.
- Retour à une version précédente : la colonne est ignorée, rien à faire.
