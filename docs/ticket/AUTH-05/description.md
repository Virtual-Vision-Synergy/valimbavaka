# AUTH-05 · Session, mot de passe et pages qui tiennent hors ligne

> Ticket GitHub [#310](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/310) · Demandé par And-Matia le 24/12/2026

Dossier : [scénario de test](scenario-test.md) · [guide d'intégration](guide.md) · [index des tickets](../README.md)

## User story

En tant que membre de l'équipe, je veux que ma session et mes pages tiennent quand je fais une pause ou que le réseau
coupe, et que moi seul connaisse mon mot de passe.

## Critères d'acceptation

1. Après 15 minutes sans rien faire, un clic ouvre la page demandée et « Déconnexion » ferme vraiment la session.
2. Un compte créé par l'administrateur change son mot de passe à la première connexion ; les comptes existants ne sont
   pas touchés. Chacun peut le changer depuis le menu du compte.
3. Sans réseau, le livreur retrouve sa dernière tournée connue, avec son heure et ses saisies en attente. Un autre compte
   ne la voit jamais.
4. Une page jamais ouverte s'ouvre sans réseau ; les caisses des dépenses sont gardées et relues au retour du réseau.
5. Le formulaire de promotion n'apparaît qu'avec `promotions.create`.

## Choix

- La tournée est gardée en mémoire seulement : les adresses et téléphones des clients ne restent pas sur le téléphone.
- Un changement choisi ferme les autres sessions du compte, comme le changement obligatoire.

## Hors périmètre

- Retrouver la tournée après avoir fermé ou rechargé l'application sans réseau.
- Obliger les comptes existants à changer de mot de passe.

## Dépend de

- [AUTH-01](../AUTH-01/description.md), [AUTH-03](../AUTH-03/description.md), [SYS-02](../SYS-02/description.md),
  [LIV-02](../LIV-02/description.md), [PRO-01](../PRO-01/description.md), [DEP-01](../DEP-01/description.md)
