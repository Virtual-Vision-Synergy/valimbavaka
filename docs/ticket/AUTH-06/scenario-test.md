# Scénario de test — AUTH-06 · Déconnexion qui tient sans réseau

Statut : ✅ tests automatiques verts · Vérifié à la main le 27/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

Tests dans `auth-service.spec.ts`.

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Déconnexion réseau coupé | Hanta, Wi-Fi coupé | page de connexion | « should clear the session on logout even if the server call fails » | ✅ | ✅ main |
| 2 | Retour du réseau | page rechargée | page de connexion, session fermée au serveur | « should close the session instead of reopening it once the network is back » | ✅ | ✅ main |
| 3 | Réseau toujours coupé | page rechargée | page de connexion, déconnexion toujours en attente | « should stay signed out while the server does not answer » | ✅ | — |
| 4 | Personne suivante | Lova se connecte, recharge | toujours Lova | « should let the next person sign in and keep their own session » | ✅ | ✅ main |
| 5 | Connexion pendant la déconnexion | réponse lente | la connexion attend, puis passe | « should close the previous session before the next person signs in » | ✅ | — |
| 6 | Serveur muet | aucune réponse | page de connexion après 5 s | « should not wait for a silent server to leave the screen » | ✅ | ✅ main |
| 7 | Déconnexion normale | réseau présent | rien en attente | « should forget the pending logout as soon as the server confirms it » | ✅ | ✅ main |
| 8 | Téléphone | 390 px, menu | mêmes résultats | — | — | ✅ main |

## Résultat de l'exécution

- À la main, le 27/12/2026 : application réelle et PostgreSQL 16, deux vendeuses, 1 366 px et 390 px. Le premier
  passage a montré 10 s d'attente avec un serveur muet ; ramené à 5 s puis rejoué.
- Tests automatiques : verts dans la CI de la PR 352, le 27/12/2026.
