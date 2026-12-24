import { PaymentMethod } from '../../../shared/models/commerce';

/** Produit du stock salon consommé par une prestation : article actif, unité courte (`u.`, `kg`, `L`), stock salon. */
export interface SalonProductRDto {
  readonly id: string;
  readonly name: string;
  readonly unit: string;
  readonly stock: number;
}

export interface TreatmentRecipeLineRDto {
  readonly productId: string;
  readonly quantity: number;
}

/** Soin proposé au salon : service actif du catalogue (SRV-01), recette = produits habituellement consommés. */
export interface TreatmentRDto {
  readonly id: string;
  readonly name: string;
  readonly minutes: number;
  readonly price: number;
  readonly recipe: readonly TreatmentRecipeLineRDto[];
}

/** Produit consommé affiché dans l'historique du jour : nom copié, quantité et unité courte de l'article. */
export interface ServiceRecordRowProductRDto {
  readonly name: string;
  readonly quantity: number;
  readonly unit: string;
  /** Quantité de la recette à l'enregistrement : 0 = hors recette, `null` = inconnue (avant SRV-05). */
  readonly recipeQuantity: number | null;
  readonly aboveRecipe: boolean;
}

/**
 * Ligne « Mes prestations du jour » (SRV-03), déduite d'un `ServiceRecordRDto` (`service-record-mapping.ts`) :
 * heure, service, cliente et produits consommés. À ne pas confondre avec `SalonServiceRDto` (catalogue SRV-01).
 */
export interface ServiceRecordRowRDto {
  readonly id: string;
  readonly number: string;
  readonly treatmentName: string;
  readonly time: string;
  readonly customer: string | null;
  readonly products: readonly ServiceRecordRowProductRDto[];
  readonly price: number;
  readonly sellerName: string;
  /** `null` : prestation enregistrée avant SRV-05, « non saisi ». */
  readonly paymentMethod: PaymentMethod | null;
  readonly aboveRecipe: boolean;
  readonly cancelled: boolean;
  readonly cancelReason: string | null;
}

/** Statut affiché d'une sortie : `LATE` est calculé (encore sortie après le retour prévu). */
export type ShootingStatus = 'OUT' | 'LATE' | 'RETURNED';

/** Ligne affichée d'une sortie : quantité sortie, et ce qu'elle est devenue (SRV-05). */
export interface ShootingRowItemRDto {
  readonly articleId: string;
  readonly name: string;
  readonly quantity: number;
  readonly returned: number;
  readonly broken: number;
  readonly lost: number;
  /** Encore dehors : ni rendu, ni cassé, ni perdu. */
  readonly remaining: number;
}

/** Sortie shooting telle qu'affichée par `ShootingList` (SHO-01 à SHO-03), issue de `ShootingRDto`. */
export interface ShootingRowRDto {
  /** Identifiant serveur, pour la réintégration (SHO-02). */
  readonly id: string;
  readonly number: string;
  readonly items: readonly ShootingRowItemRDto[];
  readonly takenBy: string;
  /** Retour prévu, horodatage local `AAAA-MM-JJTHH:MM`. */
  readonly expectedReturn: string;
  readonly status: ShootingStatus;
}

/** Statut enregistré côté serveur : `OUT` à la sortie, `RETURNED` à la réintégration (SHO-02). */
export type ShootingStoredStatus = 'OUT' | 'RETURNED';

/** Article sorti, avec le code et le nom copiés au moment de la sortie. */
export interface ShootingItemRDto {
  readonly articleId: string;
  readonly articleCode: string;
  readonly articleName: string;
  readonly quantity: number;
  readonly returnedQuantity: number;
  readonly brokenQuantity: number;
  readonly lostQuantity: number;
}

/**
 * `GET /api/v1/shootings` : sortie shooting (SHO-01), réintégrée par `POST /api/v1/shootings/{id}/return` (SHO-02).
 * `late` : encore sortie après `expectedReturnAt`.
 */
export interface ShootingRDto {
  readonly id: string;
  readonly number: string;
  readonly locationId: string;
  readonly items: readonly ShootingItemRDto[];
  readonly takenById: string | null;
  readonly takenBy: string;
  /** Instant ISO 8601 (UTC). */
  readonly expectedReturnAt: string;
  readonly note: string | null;
  readonly status: ShootingStoredStatus;
  readonly late: boolean;
  readonly createdAt: string;
  /** Instant ISO 8601 de la réintégration (SHO-02), `null` tant que la sortie est dehors. */
  readonly returnedAt: string | null;
  /** Nom complet du compte qui a réintégré, `null` tant que la sortie est dehors. */
  readonly returnedBy: string | null;
}

/**
 * `GET /api/v1/shootings/summary` (permission `shootings.track`, SHO-03) : indicateurs des sorties encore dehors.
 * `immobilizedValue` : quantité × coût d'achat, en ariary ; `unvaluedQuantity` : unités sans coût, hors valeur.
 */
export interface ShootingSummaryRDto {
  readonly outCount: number;
  readonly lateCount: number;
  readonly immobilizedValue: number;
  readonly unvaluedQuantity: number;
}

export interface ShootingItemWDto {
  readonly articleId: string;
  readonly quantity: number;
}

/** `POST /api/v1/shootings` : ni numéro, ni statut, ni auteur (attribués par le serveur). */
export interface ShootingWDto {
  readonly locationId: string;
  readonly items: readonly ShootingItemWDto[];
  /** Instant ISO 8601, dans le futur. */
  readonly expectedReturnAt: string;
  readonly note: string | null;
}

/** Article d'un retour (SRV-05) : quantités de ce retour seulement, ce qui est cassé ou perdu ne revient jamais. */
export interface ShootingReturnItemWDto {
  readonly articleId: string;
  readonly returned: number;
  readonly broken: number;
  readonly lost: number;
}

/** `POST /api/v1/shootings/{id}/return` : un article absent de la liste reste dehors. */
export interface ShootingReturnWDto {
  readonly items: readonly ShootingReturnItemWDto[];
}

export interface ServicesContextRDto {
  readonly treatments: readonly TreatmentRDto[];
  readonly products: readonly SalonProductRDto[];
  readonly today: readonly ServiceRecordRowRDto[];
}
