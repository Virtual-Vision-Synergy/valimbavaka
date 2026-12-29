# Guide d'intégration — SYS-20 · Sauvegarde surveillée et mise à jour plus sûre

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #386) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `GET /api/v1/backups/status` | permission `backups.read`, administrateur | dates et retards |
| `BACKUP_WATCH_DIR` | fichiers Docker de staging et de prod | rempli tout seul, rien à saisir |
| `deuxieme-copie.txt` | dossier des sauvegardes | heure de la dernière copie réussie |
| `KEEP_BACKUPS` | `deploy/deploy.sh` | 15 par défaut |

## Points d'attention

- La permission est ajoutée par la migration `2026_12_29-02` ; un administrateur déjà connecté la reçoit au renouvellement de sa session.
- En local, sans dossier configuré, aucune alerte.
