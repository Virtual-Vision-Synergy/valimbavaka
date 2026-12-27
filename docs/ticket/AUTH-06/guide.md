# Guide d'intégration — AUTH-06 · Déconnexion qui tient sans réseau

Statut : écrit le 27/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Ce qui change

- Serveur : rien. `/api/v1/auth/logout` peut être rappelé sans risque.
- `PendingLogout` (`core/auth/pending-logout.ts`) retient sur l'appareil qu'une déconnexion attend sa réponse. C'est
  un simple drapeau : ni jeton, ni compte (convention §9.2).
- `AuthService` : `logout` pose le drapeau avant l'appel et l'enlève quand le serveur confirme ; `refresh` refait la
  déconnexion au lieu de renouveler la session tant que le drapeau est là ; `login` attend la déconnexion en cours,
  puis enlève le drapeau.

## Points d'attention

- Toujours passer par `AuthService.logout()` : `AuthStore.signOut()` seul ne prévient pas le serveur.
- Le cookie reste sur l'appareil jusqu'au retour du réseau. Il est illisible par la page et l'application ne s'en sert
  plus que pour fermer la session.
- Un autre onglet resté ouvert sur le même compte se ferme à son prochain renouvellement, comme avant.
