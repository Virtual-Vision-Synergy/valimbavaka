import { ProductRange } from '../../../shared/models/tone';

import { ArticleUnit } from '../../article/data-access/article-models';
import { PaymentMethod, SalePaymentRDto, SaleChannel } from '../../../shared/models/commerce';

export type { PaymentMethod, SaleChannel } from '../../../shared/models/commerce';

/** Filtre du catalogue de caisse. */
export type PosCategory = 'ALL' | ProductRange;

/** Article vendable au poste de caisse (stock de l'emplacement du poste). */
export interface PosArticleRDto {
  readonly id: string;
  readonly reference: string;
  readonly barcode: string;
  readonly name: string;
  readonly price: number;
  readonly range: ProductRange;
  readonly stock: number;
  /** Vendu au kilo ou au litre : la quantité accepte 3 décimales (VTE-19). */
  readonly isDivisible?: boolean;
}

/**
 * Règle de remise d'une promotion (PRO-01) : `PERCENT` (value %), `AMOUNT` (value Ar, une fois par ticket),
 * `ITEM_AMOUNT` (value Ar par unité), `BUY_X` (une unité offerte par groupe de `value` achetées).
 */
export type PosPromotionKind = 'PERCENT' | 'AMOUNT' | 'ITEM_AMOUNT' | 'BUY_X';

/** Promotion automatique du jour, appliquée aux articles ciblés sur les canaux listés (PRO-02). */
export interface PosPromotionRDto {
  readonly id: string;
  readonly name: string;
  readonly kind: PosPromotionKind;
  readonly value: number;
  readonly articleIds: readonly string[];
  readonly channels: readonly SaleChannel[];
}

/** Ligne d'un ticket repris (ticket en attente, VTE-06). */
export interface PosTicketLineRDto {
  readonly articleId: string;
  readonly quantity: number;
  /** Part offerte (VTE-10) ; absente quand rien n'est offert. */
  readonly offeredQuantity?: number;
}

/** Vendeuse à qui la vente est attribuée (commission). */
export interface PosSeller {
  readonly id: string;
  readonly name: string;
}

/**
 * Contexte du poste : emplacement, caissière, vendeuses, canaux (identifiants du serveur), catalogue et
 * promotions automatiques du jour.
 */
export interface PosContextRDto {
  readonly location: string;
  readonly cashierName: string;
  readonly sellers: readonly PosSeller[];
  /** Vendeuse proposée d'office : le compte connecté s'il est vendeuse, sinon aucune. */
  readonly defaultSellerId: string | null;
  /** Identifiant du canal de vente du serveur pour chaque canal du poste ; absent si le canal est inactif. */
  readonly channelIds: Readonly<Partial<Record<SaleChannel, string>>>;
  /** Numéro que prendrait la prochaine vente : indicatif, le serveur donne le vrai à l'encaissement. */
  readonly ticketNumber: number;
  readonly openedAt: string;
  readonly articles: readonly PosArticleRDto[];
  readonly promotions: readonly PosPromotionRDto[];
}

/** Canal de vente actif et emplacement de stock dont il sort (`GET /api/v1/sales/form`, VTE-01). */
export interface SaleChannelOptionRDto {
  readonly id: string;
  readonly code: string;
  readonly label: string;
  readonly stockLocationId: string;
}

/** Vendeuse active proposée par le formulaire de vente. */
export interface SaleSellerRDto {
  readonly id: string;
  readonly firstName: string;
  readonly lastName: string;
  readonly salesChannelId: string | null;
}

/** Article vendable : produit fini actif avec un prix ; `stock` = quantité par emplacement (id → quantité). */
export interface SaleArticleRDto {
  readonly id: string;
  readonly code: string;
  readonly barcode: string | null;
  readonly name: string;
  readonly rangeId: string | null;
  readonly price: number;
  /** Absente d'un formulaire gardé hors ligne par une version plus ancienne : vendu à la pièce. */
  readonly unit?: ArticleUnit;
  readonly stock: Readonly<Record<string, number>>;
}

/** Promotion automatique utilisable aujourd'hui (PRO-02) : articles atteints et canaux où elle s'applique. */
export interface SalePromotionRDto {
  readonly id: string;
  readonly name: string;
  readonly kind: PosPromotionKind;
  readonly value: number;
  readonly articleIds: readonly string[];
  readonly channelIds: readonly string[];
}

/** Formulaire de vente (VTE-01) ; `nextNumber` est indicatif, le numéro réel est donné à l'enregistrement. */
export interface SaleFormRDto {
  readonly nextNumber: number;
  readonly channels: readonly SaleChannelOptionRDto[];
  readonly sellers: readonly SaleSellerRDto[];
  readonly articles: readonly SaleArticleRDto[];
  readonly promotions: readonly SalePromotionRDto[];
}

/** Ligne vendue : jamais de prix, le serveur lit celui de la fiche article. */
export interface SaleLineWDto {
  readonly articleId: string;
  readonly quantity: number;
  /** Part de la quantité offerte (VTE-10), refusée sans `sales.offer`. Absente quand rien n'est offert. */
  readonly offeredQuantity?: number;
}

/** Vente saisie au poste (`POST /api/v1/sales`). */
export interface SaleWDto {
  readonly salesChannelId: string;
  readonly sellerId: string;
  readonly paymentMethod: PaymentMethod;
  readonly lines: readonly SaleLineWDto[];
  /** Code promo saisi (VTE-04) : une demande, le serveur le vérifie et calcule la remise. Absent sans code. */
  readonly promoCode?: string;
  /** Remise de l'administrateur en ariary (VTE-14) ; le serveur la refuse à une vendeuse. Absente sans remise. */
  readonly specialDiscount?: number;
  /** Parts payées avec d'autres modes (VTE-05) : `paymentMethod` prend le reste. Absent avec un seul mode. */
  readonly otherPayments?: readonly SalePaymentRDto[];
  /** Net affiché à la caisse (VTE-18) : le serveur ne s'en sert jamais de prix, il signale l'écart au journal. */
  readonly displayedTotal?: number;
}

export type SaleStatus = 'VALIDATED' | 'CANCELLED' | 'REVERSED';

export interface SaleLineRDto {
  readonly articleId: string;
  readonly quantity: number;
  readonly offeredQuantity: number;
  readonly unitPrice: number;
  readonly lineTotal: number;
}

/** Vente enregistrée : prix figés sur les lignes, statut, totaux. */
export interface SaleRDto {
  readonly id: string;
  readonly number: string;
  readonly businessDayId: string;
  readonly businessDate: string;
  readonly salesChannelId: string;
  readonly stockLocationId: string;
  /** `null` : vente d'un autre module sans vendeuse créditée (LIV-03, commande saisie par l'administrateur). */
  readonly sellerId: string | null;
  readonly paymentMethod: PaymentMethod;
  readonly payments: readonly SalePaymentRDto[];
  readonly status: SaleStatus;
  readonly subtotal: number;
  readonly discountAmount: number;
  /** Promotion qui a donné `discountAmount` (PRO-02) ; `null` sans remise. */
  readonly promotionId: string | null;
  readonly total: number;
  readonly lines: readonly SaleLineRDto[];
  readonly createdAt: string;
  readonly createdBy: string | null;
}
