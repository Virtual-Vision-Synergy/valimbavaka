import {
  ProductRangeRDto,
  SalesChannelRDto,
} from '../../referential/data-access/referential-models';
import { SALE_CHANNELS, SaleChannel } from '../../../shared/models/commerce';
import { PageQuery } from '../../../shared/models/page-response';

/** Canaux d'une promotion : ceux de la caisse, et les commandes à livrer (PRO-05). */
export type PromotionChannel = SaleChannel | 'DELIVERY';

export const PROMOTION_CHANNELS: readonly PromotionChannel[] = [...SALE_CHANNELS, 'DELIVERY'];

/** `AMOUNT` : montant retiré une fois de la commande ; `ITEM_AMOUNT` : montant retiré sur chaque article. */
export type PromotionKind = 'PERCENT' | 'AMOUNT' | 'ITEM_AMOUNT' | 'BUY_X';
export type PromotionStatus = 'ACTIVE' | 'SCHEDULED' | 'ENDED';
/** Périmètre côté serveur : tout le catalogue, des gammes ou des articles (`targetIds`). */
export type PromotionTargetScope = 'ALL' | 'RANGES' | 'ARTICLES';

export const PROMOTION_STATUSES: readonly PromotionStatus[] = ['ACTIVE', 'SCHEDULED', 'ENDED'];

/** Choix du formulaire : `ALL` (tout le catalogue), `ARTICLES` ou l'identifiant d'une gamme du référentiel. */
export type PromotionScope = string;
export const ARTICLES_SCOPE = 'ARTICLES';
/** Même plafond que `PromotionWDto.targetIds` côté serveur. */
export const MAX_PROMOTION_ARTICLES = 100;

/** Article ciblé par une promotion. */
export interface PromotionArticle {
  readonly id: string;
  readonly name: string;
}

export interface PromotionScopeOption {
  readonly value: PromotionScope;
  /** Libellé de la gamme ; `null` pour tout le catalogue. */
  readonly label: string | null;
  /** Produits finis actifs atteints, comptés par le serveur ; `null` si le compte n'a pas pu être lu. */
  readonly articleCount: number | null;
}

/** Carte de promotion affichée dans la liste (construite depuis `PromotionRDto` par `toCardView`). */
export interface PromotionCardView {
  readonly id: string;
  readonly name: string;
  readonly description: string;
  readonly kind: PromotionKind;
  readonly value: number;
  readonly code: string | null;
  readonly startsOn: string;
  readonly endsOn: string;
  readonly uses: number;
  readonly limit: number | null;
}

/** Référentiels utiles à la création : gammes ciblables et canaux de vente (SYS-05). */
export interface PromotionReferences {
  readonly ranges: readonly ProductRangeRDto[];
  readonly channels: readonly SalesChannelRDto[];
}

/** Contexte du formulaire : référentiels et choix du périmètre. */
export interface PromotionContext extends PromotionReferences {
  readonly scopes: readonly PromotionScopeOption[];
}

/** Paramètres de `GET /api/v1/promotions` : sans statut, toutes les promotions. */
export interface PromotionListQuery extends PageQuery {
  status?: PromotionStatus;
}

/** Saisie du formulaire, avant traduction en identifiants du référentiel. */
export interface PromotionDraft {
  readonly name: string;
  readonly kind: PromotionKind;
  readonly value: number;
  readonly code: string | null;
  readonly scope: PromotionScope;
  /** Articles ciblés, lus seulement pour le périmètre `ARTICLES`. */
  readonly articleIds: readonly string[];
  readonly startsOn: string;
  readonly endsOn: string;
  readonly channels: readonly PromotionChannel[];
  readonly limit: number | null;
}

/** Miroir de `PromotionWDto` (POST /api/v1/promotions) ; le statut est déduit des dates par le serveur. */
export interface PromotionWDto {
  readonly name: string;
  readonly description: string | null;
  readonly kind: PromotionKind;
  readonly value: number;
  readonly code: string | null;
  readonly scope: PromotionTargetScope;
  readonly targetIds: readonly string[];
  readonly startsOn: string;
  readonly endsOn: string;
  readonly channelIds: readonly string[];
  readonly usageLimit: number | null;
}

/** Miroir de `PromotionRDto`. */
export interface PromotionRDto {
  readonly id: string;
  readonly name: string;
  readonly description: string | null;
  readonly kind: PromotionKind;
  readonly value: number;
  readonly code: string | null;
  readonly scope: PromotionTargetScope;
  readonly targetIds: readonly string[];
  readonly startsOn: string;
  readonly endsOn: string;
  readonly channelIds: readonly string[];
  readonly usageLimit: number | null;
  readonly usageCount: number;
  readonly status: PromotionStatus;
  readonly createdAt: string;
  readonly updatedAt: string;
  readonly version: number;
}
