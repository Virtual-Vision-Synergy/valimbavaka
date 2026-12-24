/** Canal de vente (miroir de l'énumération backend SaleChannel). */
export type SaleChannel = 'SHOP' | 'FACEBOOK' | 'PHONE';

export const SALE_CHANNELS: readonly SaleChannel[] = ['SHOP', 'FACEBOOK', 'PHONE'];

/** Mode de paiement (miroir de l'énumération backend PaymentMethod). */
export type PaymentMethod = 'CASH' | 'MVOLA' | 'ORANGE_MONEY' | 'CARD' | 'ON_DELIVERY';

/** Modes proposés à la caisse ; « à la livraison » est réservé au livreur (LIV-03). */
export const COUNTER_PAYMENTS: readonly PaymentMethod[] = ['CASH', 'MVOLA', 'ORANGE_MONEY', 'CARD'];

/** Montant d'une vente payé avec un mode (VTE-05) ; la somme des montants fait le total. */
export interface SalePaymentRDto {
  readonly paymentMethod: PaymentMethod;
  readonly amount: number;
}

/** Remise accordée à la main par l'administrateur (VTE-14) : pourcentage du net, ou montant en ariary. */
export interface SpecialDiscount {
  readonly kind: 'PERCENT' | 'AMOUNT';
  readonly value: number;
}
