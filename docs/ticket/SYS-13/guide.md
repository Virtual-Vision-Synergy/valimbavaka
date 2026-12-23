# Guide d'intégration — SYS-13 · Interface plus sobre, caisse sans défilement et coûts d'achat réservés

Statut : écrit le 23/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Cacher un coût d'achat

- Annoter le champ du DTO avec `@PurchaseCost` (`security/json/PurchaseCost.java`) : il vaut `null` dans la réponse sans
  la permission `stocks.value`. Déjà posé sur `StockRDto`, `ArticleRDto`, `InventoryLineRDto`, `SupplierReceiptRDto`,
  `SupplierReceiptLineRDto` et `StockExportRDto`.
- L'annotation ne joue que sur le JSON. Un export Excel ou PDF doit masquer la valeur lui-même : voir
  `StockMapper.toExportRDto`.
- À l'écran, tester `AuthStore.hasPermission('stocks.value')` et retirer la colonne ; ne pas afficher « 0 Ar ».

## Écrire un écran

- Jetons dans `valimbavaka-ui/src/styles/tokens.css`, éléments communs dans `components.css`. Pas de dégradé, de flou, de
  lueur, ni de texte en capitales.
- Pluriels : écrire « article(s) » dans `public/i18n/*.json` ; `PluralTranslateParser` accorde avec le dernier nombre
  passé en paramètre. Les messages d'erreur du serveur ne sont pas concernés.
- Menu : `menuExpanded` et `menuToggled` de `TopBar`, état tenu par `MainLayout`.

## Points d'attention

- **Caisse** : `.body` est la seule zone qui défile ; un bloc ajouté dans `.pay-zone` ou `.foot` prend sa hauteur aux
  articles. Sous 1024 px, `.foot` est fixe au bas de l'écran.
- **Notifications** : affichées en haut au centre, pour ne pas couvrir les boutons du bas.
- **Production** : le coût des matières reste lu par une vendeuse (PRD-05).
