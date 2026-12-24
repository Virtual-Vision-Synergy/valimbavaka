# Guide d'intégration — AUTH-05 · Session, mot de passe et pages qui tiennent hors ligne

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

La connexion, le renouvellement et la déconnexion n'envoient et ne lisent plus le jeton d'accès. Un compte créé par
l'administrateur a un mot de passe provisoire. La tournée et les caisses gardent leur dernière version reçue.

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `isSessionUrl` | `core/auth/auth-service.ts` | routes sans jeton ni nouvel essai après un 401 ; `/auth/password` n'en fait pas partie |
| `SecurityConfig.TOKEN_FREE_ROUTES` | `security/config` | le serveur ignore un jeton joint à ces trois routes |
| `User.createWithTemporaryPassword` | `feature/user/domain` | utilisé par `UserServiceImpl.createUser` ; aucune migration |
| `passwordChangeGuard` | `core/auth/auth-guard.ts` | `/password` ouverte à tout compte connecté |
| `isServerUnreachable` | `core/http/problem-detail.ts` | statut 0 ou 5xx : la dernière donnée reçue peut servir |
| `onBackOnline` | `core/offline/back-online.ts` | action à chaque retour du réseau, à appeler dans un constructeur |
| `RoundMemory` | `features/deliveries/data-access` | dernière tournée, liée au compte et au jour ; `DriverRoundRDto.lastKnownAt` la signale |

## Points d'attention

- **Test ou script qui crée un compte par l'API** : changer son mot de passe avant de s'en servir, sinon aucun droit.
- **Garder une donnée pour les coupures** : en mémoire, liée au compte si elle est personnelle, et signalée à l'écran.
- **Rechargement sans réseau** : la mémoire est vide, la tournée ne s'affiche pas.
- **Préchargement** : toutes les pages se téléchargent en tâche de fond après la première.
- **Poste qui héberge le serveur** : `ConnectivityService` y est toujours en ligne ; `onBackOnline` ne s'y déclenche pas.
