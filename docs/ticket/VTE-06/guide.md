# Guide d'intégration — VTE-06 · Mise en attente d'un ticket

Statut : ✅ rédigé le 2026-11-11 · Ticket : [#67](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/67) · [description](description.md) · [scénario de test](scenario-test.md)

## En bref

La vendeuse met le ticket courant en attente avec le bouton « Mettre en attente » ou la touche `F8` : le panier est
vidé, **aucune vente n'est enregistrée** et le poste propose le numéro suivant. La maquette VTE-02 faisait déjà ce
geste (état local) ; ce ticket ajoute le garde-fou pendant l'envoi d'un encaissement, le retour d'information sur un
ticket vide, la traduction fr/mg et les tests.

## Contrat exposé

### Endpoints backend

Aucun : l'action est purement locale au poste (aucun appel réseau, rien dans la file hors ligne).

### Services et ports Java réutilisables

- Aucun.

### Frontend

- Route : `/pos` (inchangée).
- Méthode `PosPage.hold()` (`valimbavaka-ui/src/app/features/pos/pages/pos-page/pos-page.ts`), appelée par le bouton
  (`pos-ticket.html`, sortie `hold`) et par `F8` (`pos-shortcuts.ts`, action `hold`).
- Clés i18n : `pos.toast.held` (existante), `pos.toast.holdEmpty` (nouvelle, `public/i18n/fr.json` et `mg.json`).

### Données

- Aucune table, aucune migration, aucune écriture au journal.

## Règles métier à respecter par les autres tickets

- Mettre en attente n'est pas une vente : aucun numéro de vente, aucun stock décrémenté, aucun journal.
- Ticket vide : l'action est refusée avec un avertissement. Pendant l'envoi d'un encaissement : ignorée.
- La vendeuse sélectionnée est conservée ; le règlement et le montant reçu sont remis à zéro (`PosCart.clear`).

## Fichiers concernés

- `valimbavaka-ui/src/app/features/pos/pages/pos-page/pos-page.ts` (modifié : `hold`)
- `valimbavaka-ui/src/app/features/pos/pages/pos-page/pos-page-hold.spec.ts` (nouveau)
- `valimbavaka-ui/public/i18n/fr.json`, `mg.json` (clé `pos.toast.holdEmpty`)

## Dépendances

**Ce ticket s'appuie sur** :
- [VTE-02](../VTE-02/description.md) · [guide](../VTE-02/guide.md) (poste, panier `PosCart`)
- [VTE-03](../VTE-03/description.md) · [guide](../VTE-03/guide.md) (touche `F8`)

**Ces tickets s'appuient sur lui** :
- _(rien)_

## Comment l'utiliser depuis un autre ticket

```text
PosPage.hold() : à appeler pour vider le poste sans vendre (ex. changement de vendeuse imposé).
```

## Points d'attention

- Tests exécutés en CI le 2026-11-11 (vert).

## Mise à jour du 21/12/2026 (avant déploiement en staging)

**Décision client du 21/12/2026 : les tickets en attente sont gardés sur le poste (navigateur), pas sur le serveur.**
Ce paragraphe remplace l'ancienne hypothèse (contenu perdu, simple compteur).

- **Stockage** : `shared/data-access/held-ticket-store.ts` (`HeldTicketStore` : `tickets`, `count`, `hold`, `remove`), clé
  `vvs-held-tickets` du stockage local, avec un numéro de version. Survit au rechargement et à la déconnexion ; commun
  aux onglets et à toutes les vendeuses du poste. Donnée illisible, abîmée ou d'une autre version : ignorée. Écriture
  refusée par le navigateur : le ticket vit en mémoire et la caissière est avertie. Jamais de jeton ni de prix.
- **`count` est un contrat stable** : la clôture du jour le lit.
- **Liste** : bouton « En attente » → `vvs-pos-held-dialog` (heure, vendeuse, nombre d'articles, total recalculé avec les
  promotions automatiques, hors code promo) ; Reprendre, Supprimer (avec confirmation).
- **Reprise** (`PosPage.resume`) : relit le catalogue (sans réseau, garde celui affiché). Prix, stock et promotions sont
  ceux du moment ; canal, vendeuse et règlement sont repris ; le code promo est revérifié par le serveur. Le panier en
  cours est d'abord mis en attente à son tour. Article retiré ou stock insuffisant : lignes possibles reprises, les autres
  nommées. Aucun article disponible : le ticket reste en attente.
- **Numéro** : le ticket affiche « n° prévu VTE-0042 » ; mettre en attente ne consomme plus de numéro.
- Limite : vider les données du navigateur efface les tickets ; un autre poste ne les voit pas.
