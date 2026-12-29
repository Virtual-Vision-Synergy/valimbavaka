# Guide d'intégration — SYS-21 · Liens faciles à toucher et titres dans l'ordre

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #388) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `.table` | `src/styles/components.css` | la taille minimale vaut pour tous les tableaux |
| `vvs-kpi-card` | `shared/components/kpi-card` | le libellé est un titre de niveau 2 |

## Points d'attention

- Rien à ajouter dans un nouvel écran qui utilise `.table`.
