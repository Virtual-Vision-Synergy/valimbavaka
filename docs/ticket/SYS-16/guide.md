# Guide d'intégration — SYS-16 · Écrans : lisibilité et cohérence

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Aucun changement d'API ni de données. L'essentiel tient dans `valimbavaka-ui/src/styles/components.css` ; les pages n'ont
que leurs exceptions.

## À réutiliser

| Élément | Où | Usage |
|---|---|---|
| `table-cards` | classe à ajouter à `.table` | à 640 px et moins, chaque ligne devient une fiche ; la première cellule est le titre |
| `[attr.data-label]` | sur chaque cellule sauf la première | nom de colonne affiché dans la fiche ; sans lui, la cellule prend toute la largeur |
| `full` | sur une cellule | garde son nom et prend toute la largeur (trajet, description) |
| `vvs-list-state` `titleKey` seul | état vide | n'affiche plus le message générique quand la page donne son propre titre |
| `production.finishConfirm.*`, `user.form.*` | `fr.json`, `mg.json` | nouveaux textes, présents dans les deux langues |

## Points d'attention

- **Nouveau tableau** : mettre `table-cards` et les `data-label` dès l'écriture, sinon il défile de côté sur téléphone.
- **Tableau de peu de colonnes** (articles, fournisseurs, ventes) : reste un tableau, avec des marges plus petites.
- **Colonnes masquées selon la largeur** : ces règles (`stock-page.css`, `transfer-list-page.css`) ne valent plus qu'au
  dessus de 640 px ; en fiche, tout est montré.
- **Barre du haut sur téléphone** : Journal et Déconnexion y sont masqués, ils restent dans le menu.
- **Suivi des commissions** : sans `sellerId` dans l'adresse, `CommissionsPage.shownSeller` prend la première vendeuse
  du mois et la garde quand le mois change.
- **Mot de passe provisoire** : affiché en clair à la création, comme sur « Mot de passe oublié » : l'administrateur doit
  le recopier.
- **Journal** : `StockMovementServiceImpl` écrit « Réception de l'article… » ; les anciennes lignes gardent « RECEIPT ».
