# Guide d'intégration — SYS-15 · Nombre de lignes par page dans les tableaux

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Paginer une nouvelle liste

Tout est dans `valimbavaka-ui/src/app/shared/`.

- **Liste paginée par le serveur** : une `page`, une taille créée par `rememberedPageSize('<liste>', <départ>)`
  (`utils/page-size.ts`), et `Pagination` liée aux deux (`[(page)]`, `[(size)]`). Modèle : `ArticleListPage`.
- **Page qui lance ses lectures elle-même** : ajouter `(changed)`, émis une seule fois par action, quand `page` et
  `size` sont déjà à jour. Modèle : la liste des utilisateurs.
- **Liste déjà chargée en entier** : `pageSlice` (`utils/page-slice.ts`). Lui passer le filtre pour revenir à la page 1
  quand il change ; calculer les compteurs sur la liste complète. Modèle : `StockPage`.
- **Écran ou choix qui a besoin de toutes les lignes** : `allPages` (`data-access/all-pages.ts`) lit la première page
  puis les suivantes, par 100. Une page en échec fait échouer l'ensemble : jamais de liste incomplète sans le dire.
- **Grille de cartes** : passer `CARD_PAGE_SIZES` au composant et à `rememberedPageSize`.

Le nom de liste sert de clé (`vvs-page-size:<liste>`) : en choisir un par liste, et ne plus le changer.

## API ajoutée

`GET /api/v1/articles/{articleId}/movements` : mouvements de stock d'un article, le plus récent d'abord, tous
emplacements. Permission `articles.read`, `page` à partir de 1, `size` ≤ 100 (422 au-delà), 404 si l'article est
inconnu. Code : `ArticleOverviewController.getMovements`. Le champ `recentMovements` de l'aperçu (ART-06) reste dans
l'API, mais l'écran ne l'utilise plus.

## Changements à connaître

- `StockService.receipts(query)` remplace `recentReceipts(size)`.
- `ProductionService.lots(query, …)` lit les lots ; `context()` ne les contient plus. La liste est le composant `LotList`.
- `ArticleMovements` remplace les 10 derniers mouvements de la fiche article.
- Dans l'inventaire, scanner un article ouvre sa page avant de placer le curseur sur sa quantité.

## Listes laissées telles quelles

Leur longueur est bornée : classement des articles (10, fixé par le serveur), canaux du tableau de bord, statuts de
facture, file de synchronisation du poste, livraisons et tournées d'un jour, prestations du jour, 10 derniers lots
de la fiche article, rôles et référentiels.

## Limites

- Le serveur trie sur une seule colonne : deux lignes de même valeur (même nom, même date) peuvent changer de page
  d'une lecture à l'autre. Les mouvements d'un article, triés aussi par identifiant, ne sont pas concernés.
- `allPages` charge tout le catalogue actif : au-delà de quelques milliers d'articles, passer à une recherche serveur.
