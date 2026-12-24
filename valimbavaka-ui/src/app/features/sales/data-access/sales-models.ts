import { PaymentMethod, SalePaymentRDto } from '../../../shared/models/commerce';
import {
  CommissionRateSource,
  CommissionStatus,
} from '../../commissions/data-access/commission-models';
import { CommissionBase } from '../../commissions/data-access/commission-rule-models';
import { PageQuery } from '../../../shared/models/page-response';

/** Statut d'une vente (miroir de `OperationStatus` backend) : une vente ne se supprime jamais (JNL-02). */
export type SaleStatus = 'VALIDATED' | 'CANCELLED' | 'REVERSED';

/** Article d'une vente listée (miroir de `SaleSummaryLineRDto`) : nom lu sur la fiche, total de ligne figé. */
export interface SaleSummaryLineRDto {
  readonly articleId: string;
  readonly articleName: string | null;
  readonly quantity: number;
  readonly lineTotal: number;
}

/**
 * Vente de la liste du jour (VTE-07, miroir de `SaleSummaryRDto`) : référence, heure (`createdAt`), canal, vendeuse,
 * articles, règlement, promo (`discountAmount`) et total. `salesChannelLabel` est nul pour un canal désactivé depuis,
 * `sellerName` pour une vente créditée à personne (commande livrée saisie par l'administrateur, LIV-03).
 */
export interface SaleSummaryRDto {
  readonly id: string;
  readonly number: string;
  readonly businessDate: string;
  readonly createdAt: string;
  readonly salesChannelId: string;
  readonly salesChannelLabel: string | null;
  readonly sellerId: string | null;
  readonly sellerName: string | null;
  readonly paymentMethod: PaymentMethod;
  readonly payments: readonly SalePaymentRDto[];
  readonly status: SaleStatus;
  readonly subtotal: number;
  readonly discountAmount: number;
  readonly total: number;
  readonly lines: readonly SaleSummaryLineRDto[];
}

/**
 * Filtres de `GET /api/v1/sales` : jour `yyyy-MM-dd` (aujourd'hui côté serveur s'il manque), canal et vendeuse.
 * Une vendeuse ne lit que ses ventes : le serveur ignore alors `sellerId`.
 */
export interface SalesQuery extends PageQuery {
  readonly date?: string;
  readonly salesChannelId?: string;
  readonly sellerId?: string;
  /** Ventes payées avec ce moyen, même en partie (VTE-13). */
  readonly paymentMethod?: PaymentMethod;
}

/** Filtres du récapitulatif d'un jour : les mêmes que la liste, sans la page. */
export type SaleDayQuery = Pick<SalesQuery, 'date' | 'salesChannelId' | 'sellerId'>;

/**
 * Argent d'un jour pour un moyen de paiement (miroir de `DayPaymentRDto`, VTE-13) : `net` = ventes + prestations −
 * remboursements. Les montants sont `null` tant qu'ils doivent rester masqués.
 */
export interface DayPaymentRDto {
  readonly paymentMethod: PaymentMethod;
  readonly salesCount: number;
  readonly sold: number | null;
  readonly refunded: number | null;
  readonly services: number | null;
  readonly net: number | null;
}

/** Moyens utilisés un jour (miroir de `DayPaymentsRDto`) ; `cashHidden` : espèces masquées jusqu'à la clôture. */
export interface DayPaymentsRDto {
  readonly businessDate: string;
  readonly cashHidden: boolean;
  readonly payments: readonly DayPaymentRDto[];
}

/** Article vendu dans la journée : quantité et montant remise déduite. */
export interface SoldArticleRDto {
  readonly articleId: string;
  readonly articleCode: string | null;
  readonly articleName: string | null;
  readonly quantity: number;
  readonly amount: number;
}

/** Vendeuse créditée d'au moins une vente ce jour-là : choix du filtre. */
export interface SaleDaySellerRDto {
  readonly id: string;
  readonly name: string;
}

/**
 * Réponse de `GET /api/v1/sales/day-summary` : articles vendus selon les filtres, le plus vendu d'abord, ventes
 * annulées exclues, et à part ce qui est revenu ce jour-là de ventes d'un jour précédent (VTE-12, montants positifs).
 * `netAmount` = `amount` − `returnedAmount`, le CA du tableau de bord ; `sellers` liste toutes les vendeuses du jour,
 * quels que soient les filtres.
 */
export interface SaleDaySummaryRDto {
  readonly businessDate: string;
  readonly quantity: number;
  readonly amount: number;
  readonly articles: readonly SoldArticleRDto[];
  readonly returnedQuantity: number;
  readonly returnedAmount: number;
  readonly returnedArticles: readonly SoldArticleRDto[];
  readonly netAmount: number;
  readonly sellers: readonly SaleDaySellerRDto[];
}

/** Ligne affichée dans le tableau des ventes du jour. */
export interface SaleRowRDto {
  readonly id: string;
  readonly number: string;
  readonly time: string;
  readonly channelLabel: string | null;
  readonly sellerName: string | null;
  readonly articles: string;
  readonly payments: readonly SalePaymentRDto[];
  readonly discount: number;
  readonly total: number;
  readonly status: SaleStatus;
}

/** Statut de facturation d'une vente (miroir de l'énumération backend InvoiceStatus, FAC-01). */
export type InvoiceStatus = 'PAID' | 'SENT' | 'PENDING' | 'CREDITED';

/** Ligne d'une facture émise (miroir de `InvoiceLineRDto`) : nom de l'article et prix tels qu'à l'émission. */
export interface InvoiceLineRDto {
  readonly articleId: string;
  readonly label: string;
  readonly quantity: number;
  readonly unitPrice: number;
  readonly lineTotal: number;
}

/**
 * Facture émise à l'encaissement d'une vente (FAC-01, miroir de `InvoiceRDto`) : instantané figé de la vente, jamais
 * modifié ni supprimé. `sellerName` est nul pour une vente créditée à personne (commande livrée, LIV-03),
 * `salesChannelLabel` si le canal a été désactivé entre-temps, `issuerNif` tant que le NIF n'est pas configuré.
 */
export interface InvoiceRDto {
  readonly id: string;
  readonly number: string;
  readonly saleId: string;
  readonly saleNumber: string;
  readonly issuedAt: string;
  readonly businessDate: string;
  readonly status: SaleStatus;
  readonly salesChannelLabel: string | null;
  readonly sellerId: string | null;
  readonly sellerName: string | null;
  readonly paymentMethod: PaymentMethod;
  readonly payments: readonly SalePaymentRDto[];
  readonly issuerName: string;
  readonly issuerNif: string | null;
  readonly subtotal: number;
  readonly discountAmount: number;
  readonly total: number;
  readonly lines: readonly InvoiceLineRDto[];
}

export interface InvoiceLineView {
  readonly label: string;
  readonly quantity: number;
  readonly total: number;
}

/**
 * Facture telle que le document papier l'affiche : la facture émise par le serveur (`toInvoiceView`) ou, pour une
 * vente qui n'en a pas (antérieure à FAC-01), un aperçu construit depuis la vente (`toInvoicePreview`) sans numéro ni
 * date d'émission. Un avoir motivé (FAC-04) ne se supprime pas : il compense la facture.
 */
export interface InvoiceView {
  readonly number: string | null;
  readonly issuedAt: string | null;
  readonly status: InvoiceStatus;
  readonly saleNumber: string;
  readonly channelLabel: string | null;
  readonly sellerName: string | null;
  readonly payments: readonly SalePaymentRDto[];
  readonly issuerName: string;
  readonly issuerNif: string | null;
  readonly lines: readonly InvoiceLineView[];
  readonly subtotal: number;
  readonly discountLabel: string | null;
  readonly discount: number;
  readonly total: number;
}

/** Ligne du détail d'une vente (miroir de `SaleDetailLineRDto`) : article nommé, prix unitaire figé. */
export interface SaleDetailLineRDto {
  readonly articleId: string;
  readonly articleCode: string | null;
  readonly articleName: string | null;
  readonly quantity: number;
  /** Part de la quantité offerte (VTE-10) : sa valeur est dans la remise. */
  readonly offeredQuantity: number;
  readonly unitPrice: number;
  readonly lineTotal: number;
}

/** Promotion à l'origine de la remise (miroir de `SaleDetailPromotionRDto`) ; `code` nul si elle est automatique. */
export interface SaleDetailPromotionRDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
}

/** Facture émise pour la vente (miroir de `SaleDetailInvoiceRDto`) : le document complet reste sur l'API facture. */
export interface SaleDetailInvoiceRDto {
  readonly id: string;
  readonly number: string;
  readonly issuedAt: string;
  readonly status: SaleStatus;
}

/**
 * Commission de la vente et règle appliquée (miroir de `SaleDetailCommissionRDto`, COM-02) : `rateSource` dit d'où
 * vient le taux, `ruleName` nomme la règle du canal quand c'en est la source, `base` dit si le taux porte sur le CA
 * ou sur la marge.
 */
export interface SaleDetailCommissionRDto {
  readonly id: string;
  readonly revenue: number;
  readonly baseAmount: number;
  readonly base: CommissionBase;
  readonly rate: number;
  readonly rateSource: CommissionRateSource;
  readonly ruleId: string | null;
  readonly ruleName: string | null;
  readonly amount: number;
  readonly status: CommissionStatus;
  /** Calculée sur la marge alors qu'un article vendu n'a aucun coût d'achat connu : il ne rapporte aucune marge. */
  readonly costMissing: boolean;
}

/**
 * Détail d'une vente (VTE-09, miroir de `SaleDetailRDto`) : lignes nommées, promotion, facture et commission.
 * `promotion`, `invoice` et `commission` sont nuls quand il n'y en a pas ; `sellerName` pour une vente sans vendeuse.
 */
export interface SaleDetailRDto {
  readonly id: string;
  readonly number: string;
  readonly businessDate: string;
  readonly createdAt: string;
  readonly salesChannelId: string;
  readonly salesChannelLabel: string | null;
  readonly sellerId: string | null;
  readonly sellerName: string | null;
  readonly paymentMethod: PaymentMethod;
  readonly payments: readonly SalePaymentRDto[];
  readonly status: SaleStatus;
  readonly subtotal: number;
  readonly discountAmount: number;
  /** Part de la remise accordée par l'administrateur (VTE-14). */
  readonly specialDiscountAmount: number;
  readonly total: number;
  readonly promotion: SaleDetailPromotionRDto | null;
  readonly lines: readonly SaleDetailLineRDto[];
  readonly invoice: SaleDetailInvoiceRDto | null;
  readonly commission: SaleDetailCommissionRDto | null;
}
