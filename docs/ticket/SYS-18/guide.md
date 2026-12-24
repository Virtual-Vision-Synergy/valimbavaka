# Guide d'intégration — SYS-18 · Utiliser l'application au téléphone

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Règles communes dans les styles partagés, puis corrections écran par écran. Ni API ni migration.

## À réutiliser

| Élément | Où | Remarque |
|---|---|---|
| Espacements réduits | `src/styles/tokens.css` | à 640 px et moins, `--space-5`, `--space-6` et `--space-8` rétrécissent |
| Taille au doigt | `src/styles/components.css` | `.btn` et `.input` : 44 px, texte de 16 px sur téléphone |
| `isPhone()` | `shared/utils/is-phone.ts` | à la création du composant ; ne suit pas une rotation |
| Champs « Du » et « Au » | classe `.date-field` | côte à côte, libellé au-dessus, à 640 px et moins |
| `DayPayments` | `features/sales/components/day-payments` | reçoit aussi `summary` et `expenses` pour le net |
| `SoldArticles` | `features/sales/components/sold-articles` | plié sur téléphone ; ne donne plus le net |

## Points d'attention

- **Texte de 16 px** : en dessous, l'iPhone zoome sur le champ touché et ne revient pas.
- **Raccourcis clavier** : `kbd` est masqué quand l'écran se touche ; ne pas y mettre une information utile.
- **Liste des ventes** : elle devient une liste de cartes selon la largeur de son conteneur, pas celle de l'écran.
- **Montants masqués** : seul l'affichage les cache ; `GET /api/v1/sales/day-summary` les renvoie encore.
