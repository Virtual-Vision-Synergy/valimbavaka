# Scénario de test — SYS-16 · Écrans : lisibilité et cohérence

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un administrateur, une vendeuse, un livreur ; des articles, ventes, transferts et un lot planifié.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = vu sur l'application (voir « Résultat »).

## Lecture sur téléphone (390 × 844)

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Défilement de côté | tous les écrans, administrateur et vendeuse | aucun, page ou tableau | — (à la main) | — | ✅ main |
| 1b | Tableau en fiches | Stocks, Baume solaire | Entrepôt 8, Boutique 0, Livraison 0, Salon 0, 8 / 12 | — (à la main) | — | ✅ main |
| 1c | Graphique du mois | Rapports, vente du 23 | le 23 est visible sans défiler | — (à la main) | — | ✅ main |
| 1d | Ligne d'article | transfert, réception, commande | quantité et retrait côte à côte | — (à la main) | — | ✅ main |
| 1e | Titre de la barre du haut | « Commissions calculées » | entier | — (à la main) | — | ✅ main |

## Ordinateur (1366 × 768)

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Fiche fournisseur | Emballages Import | « Désactiver » sous le nom, sans le recouvrir | — (à la main) | — | ✅ main |
| 2b | Panneau de détail | transfert TRF-0010 | sous la barre du haut, qui reste accessible | — (à la main) | — | ✅ main |
| 3 | Menu | ouvrir Utilisateurs | l'entrée est visible | `main-layout.spec.ts` « should scroll the menu to the entry of the opened page » | ☐ | ✅ main |
| 3b | Formulaire article | bas de page non atteint | « Enregistrer l'article » visible | — (à la main) | — | ✅ main |

## Actions et textes

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 4 | Terminer un lot | LOT-00002 | question avec l'article et la quantité | `production-page-status.spec.ts` « Terminer demande d’abord une confirmation, et Annuler ne termine rien » | ☐ | ✅ main |
| 4b | Confirmer | « Terminer le lot » | lot terminé, boutons retirés | `production-page-status.spec.ts` « Terminer un lot en cours le passe à Terminé et retire ses boutons » | ☐ | ☐ |
| 4c | Refus du serveur | stock insuffisant | statut gardé, erreur affichée | `production-page-status.spec.ts` « garde le statut et affiche l’erreur quand le serveur refuse (stock insuffisant) » | ☐ | ☐ |
| 5 | Nouvel utilisateur vide | Enregistrer | un message par champ, rien n'est envoyé | `user-form-page.spec.ts` « should name each missing field and send nothing » | ☐ | ✅ main |
| 5b | Mot de passe provisoire | avant toute saisie | « Au moins 15 caractères » | `user-form-page.spec.ts` « should say how long the provisional password must be before any mistake » | ☐ | ✅ main |
| 5c | Création | livreur | compte envoyé avec le mot de passe saisi | `user-form-page.spec.ts` « should create the account with the password typed by the administrator » | ☐ | ☐ |
| 5d | Rapports sans période précédente | décembre 2026 | « Pas de comparaison » | `reports-page.spec.ts` (indicateurs sans référence) | ☐ | ✅ main |
| 5e | Journal, mouvement de stock | réception de 12 savons | « Réception de l'article ART-0031 · … : 12 » | `StockMovementServiceImplTest.record_validMovement_savesItAndTracesItInTheJournal` | ☐ | ☐ |
| 5f | Titre de l'écran salon | Salon & shooting | titre en haut de page | `services-page.spec.ts` « should title the screen like the menu entry » | ☐ | ✅ main |
| 6 | Commissions, administrateur | sans vendeuse dans l'adresse | première vendeuse du mois affichée et choisie | `commissions-page.spec.ts` « should open on the first seller of the month and let an administrator pick another » | ☐ | ✅ main |
| 6b | Aucune vendeuse ce mois-ci | liste vide | message, aucun appel | `commissions-page.spec.ts` « should tell an administrator when no seller has a commission this month » | ☐ | ☐ |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Vendeuse, téléphone : Stocks, Ventes, Dépenses | tout se lit sans défiler de côté | 🧪 |
| R2 | Administrateur, PC : terminer un lot | confirmation, puis stock à jour | 🧪 |
| R3 | Passer en malgache : Utilisateurs, Production, Inventaire | textes compréhensibles, rien de coupé | 🧪 |
| R4 | Faire une réception, puis ouvrir le journal | « Réception de l'article… » | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : écrans parcourus et comparés avant/après sur une base jetable, en administrateur et vendeuse à
  1366 px et 390 px, en livreur à 390 px. Serveur v1.5.0 : le texte du journal (5e) n'a pas pu être vu.
- Non vu : affichage en malgache et thème sombre.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
