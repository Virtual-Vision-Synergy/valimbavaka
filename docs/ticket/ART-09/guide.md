# Guide d'intégration — ART-09 · Archiver un article qu'on ne vend plus

Statut : écrit le 28/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## API

- `PATCH /api/v1/articles/{id}/status` existe depuis ART-01 et ne change pas (permission `articles.update`). Aucune
  migration. Le journal d'audit dit maintenant « Archivage » et « Réactivation ».

## Où regarder

- Bouton et confirmation : `features/articles/components/article-archive`.
- Fiche : `article-detail-page`. Filtre : `article-list-page` (`status`), aussi appliqué à l'export.
- Textes : `articles.archive`, `articles.filter.status`.

## Points d'attention

- « Archivé » à l'écran correspond à `active = false` sur le serveur.
- Le stock restant est encore compté à la clôture et à l'inventaire, et compte dans la valeur du stock.
- Pour transférer ou sortir ce reste après coup, il faut d'abord réactiver l'article.
- Un poste déjà ouvert garde l'article à l'écran jusqu'au prochain chargement de la caisse ; le serveur refuse la vente.
