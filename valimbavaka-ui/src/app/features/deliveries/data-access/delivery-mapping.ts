import {
  DeliveryArticle,
  DeliveryOrderLineRDto,
  DeliveryBoardRDto,
  DeliveryDriverRDto,
  DeliveryOrderRDto,
  DeliveryOrderStatus,
  DeliveryRDto,
  DeliveryRoundRDto,
  DriverRoundRDto,
} from './delivery-models';
import { formatInstant } from '../../../shared/utils/format-date';

/** Fuseau métier : les jours de tournée et les heures affichées sont ceux d'Antananarivo. */
export const BUSINESS_TIME_ZONE = 'Indian/Antananarivo';

/** Jour courant à Antananarivo au format ISO `yyyy-MM-dd` (jour de tournée par défaut). */
export function businessToday(now: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: BUSINESS_TIME_ZONE }).format(now);
}

/** « Tojo N. » : prénom et initiale du nom, comme sur la maquette. */
export function driverLabel(driver: DeliveryDriverRDto): string {
  const initial = driver.lastName.trim().charAt(0);
  return initial ? `${driver.firstName} ${initial}.` : driver.firstName;
}

export function timeOf(instant: string): string {
  return new Intl.DateTimeFormat('fr-FR', {
    timeZone: BUSINESS_TIME_ZONE,
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(instant));
}

/** « 08/11/2026 09:15 » : jour et heure d'Antananarivo d'une étape de l'historique (LIV-06). */
export function eventTime(instant: string): string {
  return formatInstant(instant);
}

function toArticle(line: DeliveryOrderLineRDto): DeliveryArticle {
  return { id: line.articleId, name: line.articleName, quantity: line.quantity };
}

/** Une commande de l'API en carte du tableau ; son historique est lu à part (`DeliveryService.history`). */
export function toDelivery(order: DeliveryOrderRDto, today: string): DeliveryRDto {
  return {
    id: order.id,
    number: order.number,
    time: timeOf(order.createdAt),
    customerName: order.customerName,
    district: order.district ?? '',
    address: order.district ? `${order.district}, ${order.address}` : order.address,
    street: order.address,
    phone: order.customerPhone,
    channel: null,
    articles: order.lines.map(toArticle),
    amount: order.amount,
    discount: order.discountAmount,
    prepaid: false,
    status: order.status,
    roundId: order.driverId,
    stop: order.stopNumber,
    scheduledDate: order.scheduledDate,
    late: isPendingStop(order.status) && order.scheduledDate < today,
    note: order.note,
    failureReason: order.failureReason,
    paymentMethod: order.paymentMethod,
    cancellationReason: order.cancellationReason,
    saleCancelled: order.saleCancelled,
    version: order.version,
    changedAt: order.updatedAt,
  };
}

/**
 * Libellé du paiement d'une commande livrée : la façon dont le client a payé, « Encaissée » sans précision, ou « Vente
 * annulée » quand un avoir ou une annulation est passé depuis (JR-10).
 */
export function paidKey(delivery: DeliveryRDto): string {
  if (delivery.saleCancelled) {
    return 'deliveries.card.saleCancelled';
  }
  if (delivery.prepaid) {
    return 'deliveries.card.prepaid';
  }
  return delivery.paymentMethod
    ? `deliveries.paidBy.${delivery.paymentMethod}`
    : 'deliveries.card.collected';
}

/** Ordre de passage : les commandes en retard d'abord (jour le plus ancien), puis l'arrêt dans la tournée. */
function byDayThenStop(a: DeliveryRDto, b: DeliveryRDto): number {
  return a.scheduledDate.localeCompare(b.scheduledDate) || (a.stop ?? 0) - (b.stop ?? 0);
}

/**
 * Tableau d'un jour : une tournée par livreur ayant au moins une commande (ordre de la liste des livreurs). Les
 * commandes annulées sont gardées : le tableau ne les montre qu'avec le filtre « Annulée » (LIV-06).
 */
export function toBoard(
  orders: readonly DeliveryOrderRDto[],
  drivers: readonly DeliveryDriverRDto[],
  today: string = businessToday(),
): DeliveryBoardRDto {
  const deliveries = orders.map((order) => toDelivery(order, today)).sort(byDayThenStop);
  const driverIds = new Set(deliveries.map((delivery) => delivery.roundId));
  const rounds: DeliveryRoundRDto[] = drivers
    .filter((driver) => driverIds.has(driver.id))
    .map((driver) => ({
      id: driver.id,
      name: driverLabel(driver),
      driverName: driverLabel(driver),
    }));
  for (const id of driverIds) {
    if (id && !rounds.some((round) => round.id === id)) {
      rounds.push({ id, name: '—', driverName: '—' });
    }
  }
  return { rounds, deliveries };
}

/** Délai pendant lequel le serveur accepte d'annuler la dernière action d'une livraison (LIV-05). */
export const UNDO_WINDOW_MS = 5 * 60_000;

/**
 * Dernière action annulable (LIV-05) : livrée ou en échec depuis moins de 5 minutes, sauf si la vente est déjà annulée.
 * Indicatif : le serveur reste juge du délai (409 passé ce délai).
 */
export function isUndoable(delivery: DeliveryRDto, now: number): boolean {
  const changed = Date.parse(delivery.changedAt);
  const recent = Number.isFinite(changed) && now - changed <= UNDO_WINDOW_MS;
  return recent && (isCollected(delivery) || delivery.status === 'FAILED');
}

/** Argent réellement encaissé : livrée, et sa vente n'a pas été annulée depuis (LIV-10), comme à la clôture. */
export function isCollected(delivery: DeliveryRDto): boolean {
  return delivery.status === 'DELIVERED' && !delivery.saleCancelled;
}

/** Arrêt encore à faire : ni livré ni en échec (une commande à préparer peut être livrée d'un geste, LIV-01). */
export function isPendingStop(status: DeliveryOrderStatus): boolean {
  return status === 'TO_PREPARE' || status === 'ON_ROUND';
}

/**
 * Tournée du jour d'un livreur (LIV-02) : ses commandes en retard, puis celles du jour dans l'ordre des arrêts
 * (`stopNumber` croissant) ; les commandes annulées sont écartées.
 */
export function toDriverRound(
  orders: readonly DeliveryOrderRDto[],
  driver: DeliveryDriverRDto,
  day: string,
): DriverRoundRDto {
  const stops = orders
    .filter((order) => order.status !== 'CANCELLED')
    .map((order) => toDelivery(order, day))
    .sort(byDayThenStop);
  const label = driverLabel(driver);
  return { round: { id: driver.id, name: label, driverName: label }, date: day, stops };
}
