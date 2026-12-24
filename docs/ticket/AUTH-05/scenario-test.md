# Scénario de test — AUTH-05 · Session, mot de passe et pages qui tiennent hors ligne

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un administrateur, une vendeuse et un livreur ; journée ouverte ; 3 commandes du jour affectées au livreur, stock à
  l'emplacement Livraison ; une promotion active.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main (voir « Résultat »).

## Session

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Clic après expiration | pause, puis « Ventes » | la page Ventes s'ouvre | — | — | ✅ main |
| 1b | Déconnexion après expiration | pause, « Déconnexion », rechargement | page de connexion ; la session ne revient pas | — | — | ✅ main |
| 1c | Jeton absent des routes de session | `/login`, `/refresh`, `/logout` | aucun `Authorization` | `auth-interceptor.spec.ts` « should leave the token out of the calls that open, renew or close the session » | ☐ | — |
| 1d | Jeton présent ailleurs | `/auth/password` | `Authorization` envoyé | `auth-interceptor.spec.ts` « should send the token to change the password » | ☐ | — |
| 1e | Ancienne version de l'interface | jeton expiré joint à `/refresh` | 200 | `AuthSecurityIT.refresh_invalidAccessTokenSentAlong_renewsTheSessionFromTheCookie` | ☐ | ✅ main |
| 1f | Idem à la déconnexion | jeton expiré joint à `/logout` | 204, puis `/refresh` 401 | `AuthSecurityIT.logout_invalidAccessTokenSentAlong_closesTheSession` | ☐ | ✅ main |
| 1g | Les autres routes restent fermées | jeton expiré vers `/me` | 401 | `AuthSecurityIT.me_invalidAccessToken_returns401` | ☐ | ✅ main |

## Mot de passe

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Compte créé | nouvelle vendeuse | `passwordChangeRequired` vrai | `UserServiceImplTest.createUser_sellerWithChannelAndCommission_savesSellerTerms` | ☐ | ✅ main |
| 2b | Première connexion | mot de passe provisoire | page imposée, aucun droit, 403 sur les ventes | — | — | ✅ main |
| 2c | Page imposée | compte provisoire | « Se déconnecter », pas « Annuler » | `password-change-page.spec.ts` « should offer to log out while the change is required, not to cancel » | ☐ | ✅ main |
| 2d | Changement choisi | lien du menu | page ouverte, « Annuler » ramène à l'accueil | `password-change-page.spec.ts` « should let a signed-in user change the password or go back », `auth-guard.spec.ts` « passwordChangeGuard should open the password page to any signed-in account » | ☐ | ✅ main |
| 2e | Lien du menu | vendeuse ; livreur (Profil) | « Changer mon mot de passe » | `main-layout.spec.ts` « should link to the change of password from the account block (AUTH-05) » | ☐ | ✅ main |
| 2f | Mot de passe actuel faux | — | « Le mot de passe actuel est incorrect. », toujours connecté | — | — | ✅ main |
| 2g | Changement après une pause | jeton expiré | changé, sans repasser par la connexion | — | — | ✅ main |

## Hors ligne

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 3 | Tournée rouverte sans réseau | Historique, puis Tournée | mêmes arrêts, « Dernière tournée connue, reçue à HH:MM » | `round-memory.spec.ts` « rend la dernière tournée reçue, avec son heure », `driver-round-offline.spec.ts` « dit que la tournée affichée est la dernière connue, et la relit à la demande » | ☐ | ✅ main |
| 3b | Saisie en attente | « Livré et encaissé » hors ligne | arrêt livré, « vos saisies (1) sont gardées », arrêt suivant proposé | — | — | ✅ main |
| 3c | Livrée avant la coupure | réponse reçue, puis coupure | l'arrêt reste livré | `round-memory.spec.ts` « garde « livrée » un arrêt enregistré par le serveur avant la coupure » | ☐ | — |
| 3d | Autre compte | deuxième livreur sur le même téléphone | erreur, jamais la tournée du premier | `round-memory.spec.ts` « ne montre jamais la tournée d’un autre compte » | ☐ | — |
| 3e | Retour du réseau | rien en file ; une saisie en file | tournée relue ; relue après l'envoi | `driver-round-offline.spec.ts` « relit la tournée au retour du réseau », « attend la fin de l’envoi des saisies avant de relire la tournée » | ☐ | ✅ main |
| 4 | Page jamais ouverte | Dépenses, Synchronisation après la coupure | la page s'ouvre | — | — | ✅ main |
| 4b | Caisses relues | Dépenses ouverte pendant la coupure | bouton actif au retour du réseau | `expenses-page.spec.ts` « relit les caisses et la liste au retour du réseau (AUTH-05) », `back-online.spec.ts` « should run at each return of the network, never at the start » | ☐ | ✅ main |
| 4c | Caisses gardées | deuxième coupure | saisie possible, dépense en file puis enregistrée | `referential-service.spec.ts` « should give the last stock locations when the server cannot be reached » | ☐ | ✅ main |
| 4d | Rien reçu avant la coupure | — | erreur, comme avant | `referential-service.spec.ts` « should fail when nothing was received before the outage » | ☐ | ✅ main |

## Promotions

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | Vendeuse | sans `promotions.create` | liste sur toute la largeur, pas de formulaire | `promotion-list-page.spec.ts` « n’affiche pas le formulaire de création sans promotions.create (AUTH-05) » | ☐ | ✅ main |
| 5b | Administrateur | avec `promotions.create` | formulaire affiché | même test | ☐ | ✅ main |

## Résultat de l'exécution

- 24/12/2026, application réelle (serveur, base neuve, navigateur), jeton d'accès réduit à 20 s (accepté 80 s avec la
  tolérance d'horloge) : tous les cas « main » passent, sans erreur JavaScript.
- Tests automatiques : compilés, non exécutés ; à lancer en CI.
- À vérifier : les textes malgaches par une personne qui parle la langue ; une vraie coupure de Wi-Fi sur le téléphone du
  livreur.
