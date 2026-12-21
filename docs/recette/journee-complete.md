# Scénario de recette — une journée complète

Une journée de travail, de l'arrivage du matin à la clôture du soir, puis le lendemain matin. À rejouer avant chaque
mise en production, sur une base neuve ou en staging, **jamais en production** (les ventes ne s'effacent pas).

## Pré-requis

- Comptes : un administrateur, deux vendeuses (Hanta, Lova) à 5 % de commission, un livreur (Solo).
- Articles : savon (pièce, 10 000 Ar), huile (pièce, 33 333,33 Ar), argile (kg, 20 000 Ar), beurre brut (matière
  première, kg) ; un fournisseur.

## Jour 1

| Heure | Qui | Action | Attendu | Statut |
|---|---|---|---|---|
| 07h30 | Admin | Réception : 100 savons, 50 huiles, 20 kg d'argile, 10 kg de beurre | stock de l'entrepôt augmenté d'autant | ✅ recette |
| 07h30 | Admin | Code promo NOEL10, 10 %, boutique, valable le jour même | enregistré | ✅ recette |
| 07h45 | Hanta | Encaisser avant l'ouverture | 409, aucune vente | ✅ recette |
| 08h00 | Hanta | Ouvrir la journée | 403 | ✅ recette |
| 08h00 | Admin | Ouvrir : boutique 40 savons, 20 huiles, 10 kg ; livraison 10 savons ; salon 5 savons | stock déplacé de l'entrepôt vers chaque lieu | ✅ recette |
| 08h05 | Admin | Ouvrir une seconde fois | 409 | ✅ recette |
| 09h00 | Hanta | 3 savons, espèces | 30 000 Ar | ✅ recette |
| 09h10 | Hanta | 2 huiles et 1 savon, MVola | 76 666,66 Ar | ✅ recette |
| 09h20 | Hanta | 1,5 kg d'argile, espèces | 30 000 Ar | ✅ recette (API, voir limites) |
| 09h30 | Hanta | 2 savons avec NOEL10 | 18 000 Ar | ✅ recette |
| 09h40 | Lova | 1 savon par carte, puis 1 huile en espèces | 10 000 Ar et 33 333,33 Ar | ✅ recette |
| 09h50 | Hanta | 0,5 savon ; 999 huiles | 422 ; 409 | ✅ recette |
| 10h00 | Solo | Enregistrer une vente | 403 | ✅ recette |
| 10h00 | Lova | Ouvrir la vente de Hanta | introuvable (404) ; elle ne voit que ses 2 ventes | ✅ recette |
| 10h30 | Hanta | 2 commandes à livrer : 2 savons, puis 1 | 2 arrêts dans la tournée de Solo | ✅ recette |
| 11h00 | Solo | Livrer le 1ᵉʳ arrêt, annuler, livrer de nouveau | stock et chiffre suivent chaque geste, une seule vente comptée | ✅ recette |
| 11h15 | Solo | 2ᵉ arrêt : cliente absente | article revenu à l'entrepôt | ✅ recette |
| 11h30 | Hanta | Prestation « Soin visage » avec 1 savon | savon retiré du salon, commission au taux du service | ✅ recette |
| 13h00 | Admin | Produire 5 huiles avec 4 kg de beurre | +5 huiles, −4 kg de beurre | ✅ recette |
| 14h00 | Admin | 2 savons au shooting, puis retour | sortis, puis rendus à l'entrepôt | ✅ recette |
| 14h30 | Admin, Hanta | Réassort de 10 savons ; Hanta en rend 2 | boutique +8, entrepôt −8 | ✅ recette |
| 15h00 | Admin | 2ᵉ réception : 20 savons à 5 000 Ar | entrepôt +20 | ✅ recette |
| 16h00 | Admin | Avoir sur la vente d'argile | 1,5 kg rendu, −30 000 Ar | ✅ recette |
| 17h30 | Admin | Comparer les chiffres | **187 999,99 Ar** dans le livre des ventes, les ventes par canal et le rapport | ✅ recette |
| 18h30 | Admin | Verrouiller sans compter | refusé | ✅ recette |
| 18h35 | Admin | Compter : 1 huile manquante sans motif, puis motif « Perte » | verrou refusé, puis possible | ✅ recette |
| 18h40 | Admin | Compter les espèces | espèces, autres règlements et livraison totalisent le chiffre net | ✅ recette |
| 18h45 | Hanta, admin | Verrouiller | 403 pour la vendeuse ; accepté pour l'administrateur | ✅ recette |
| 18h50 | Hanta | Encaisser après la clôture | 409 | ✅ recette |

Après chaque étape, le stock affiché de chaque article dans chaque lieu est comparé au stock attendu.

## Jour 2

| Action | Attendu | Statut |
|---|---|---|
| Lire les stocks au matin | identiques à ceux du soir | ✅ recette |
| Encaisser avant l'ouverture | 409 | ✅ recette |
| Ouvrir avec 5 savons de plus, vendre 1 savon | stock et numéro suivants corrects | ✅ recette |
| Avoir sur la 1ʳᵉ vente de la veille | daté du jour 2, 3 savons rendus | ✅ recette |
| Relire le chiffre de la veille | inchangé | ✅ recette |
| Lire le chiffre du jour 2 | 10 000 − 30 000 = −20 000 Ar dans les trois écrans | ✅ recette |

## Résultat de l'exécution

- 22/12/2026, base neuve, version de la branche de mise en production.
- Jour 1 : 60 contrôles sur 60. Jour 2 : 11 sur 11, avec un vrai passage de minuit (heure de Madagascar).
- Les actions de ces deux jours passent par l'API ; les mêmes gestes à l'écran sont dans les scénarios des tickets
  (section « Recette du 22/12/2026 »).
- Second passage après la mise à jour des dépendances ([#253](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/253)), sur `develop` :
  jour 1 rejoué (60 sur 60), puis une journée tirée au hasard : ventes, retours, transferts, livraisons et ventes
  simultanées, comparés à un calcul indépendant (24 contrôles sur 24 : stock, livre des ventes, canaux, rapports).
  Le jour 2 n'a pas été rejoué sur cette version (il faut un vrai passage de minuit).

## Limites connues

- À la caisse, les boutons + et − ajoutent des unités entières : une vente de 1,5 kg n'est pas saisissable à l'écran.
- Un transfert ou un retour accepte une fraction de pièce ; la vente, elle, la refuse.
- Une prestation de salon n'a pas de mode de paiement : elle est affichée à part à la clôture, hors chiffre des ventes.
- Une livraison marquée dans les 5 secondes avant la fermeture de l'onglet peut ne pas être envoyée.
