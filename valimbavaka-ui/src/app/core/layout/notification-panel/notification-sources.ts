import { HttpClient } from '@angular/common/http';
import { Observable, forkJoin, map } from 'rxjs';
import { PageResponse } from '../../../shared/models/page-response';
import { formatAriary } from '../../../shared/pipes/ariary-pipe';
import { formatInstant } from '../../../shared/utils/format-date';

export type NotificationKind = 'stock' | 'delivery' | 'day' | 'gap' | 'cash' | 'backup';

/** Notification affichée dans la cloche ; `messageKey` + `params` sont traduits à l'affichage. */
export interface AppNotification {
  /** Stable d'un chargement à l'autre (l'état « lu » en dépend) et préfixé par la source : `stock:…`. */
  readonly id: string;
  readonly kind: NotificationKind;
  readonly messageKey: string;
  readonly params: Readonly<Record<string, string | number>>;
  readonly route: string;
  /** Ancienneté de l'événement ; nulle quand le serveur n'en donne pas l'heure (rien n'est inventé). */
  readonly minutesAgo: number | null;
}

/** Une lecture d'API, faite seulement si le compte possède toutes les `permissions`. */
export interface NotificationSource {
  readonly key: NotificationKind;
  readonly permissions: readonly string[];
  load(http: HttpClient, now: Date): Observable<readonly AppNotification[]>;
}

/** Champs lus de `StockAlertRDto` (STK-04). */
export interface StockAlertView {
  readonly articleId: string;
  readonly name: string;
  readonly quantity: number;
}

/** Champs lus de `DeliveryOrderRDto` (LIV-04). */
export interface FailedDeliveryView {
  readonly id: string;
  readonly number: string;
  readonly customerName: string;
  readonly updatedAt: string;
}

/** Champs lus de `WithdrawalRDto` (DEP-02). */
export interface WithdrawalView {
  readonly id: string;
  readonly businessDate: string;
  readonly status: 'PREPARED' | 'VALIDATED' | 'CANCELLED';
  readonly amount: number;
  readonly receivedAmount: number | null;
  readonly beneficiary: string;
  readonly recordedByName: string;
  readonly createdAt: string;
}

/** `DayStatusRDto` (SRV-06) : la journée d'aujourd'hui et la précédente, sans la grille d'ouverture. */
export interface DayStatusRDto {
  readonly businessDate: string;
  readonly status: 'OPEN' | 'CLOSED' | null;
  readonly previousDay: string | null;
  readonly previousDayStatus: 'OPEN' | 'CLOSED' | null;
}

/** `BackupStatusRDto` (SYS-20). */
export interface BackupStatusRDto {
  readonly lastBackupAt: string | null;
  readonly backupLate: boolean;
  readonly lastCopyAt: string | null;
  readonly copyLate: boolean;
}

const BUSINESS_TIME_ZONE = 'Indian/Antananarivo';
/** Heure de la boutique à partir de laquelle une journée encore ouverte est signalée. */
const CLOSING_HOUR = 18;
const MAX_STOCK_OUTS = 5;
const PAGE_SIZE = 100;
const MINUTE_MS = 60_000;
const DAY_MS = 24 * 60 * MINUTE_MS;
/** Un décaissement préparé se rappelle jusqu'à sa remise : la plus longue période que le serveur accepte. */
const PREPARED_DAYS = 365;

/** Une notification par article en rupture (5 au plus), une seule pour tous les autres articles sous le seuil. */
export function stockNotifications(alerts: PageResponse<StockAlertView>): AppNotification[] {
  const stockOuts = alerts.items
    .filter((alert) => alert.quantity <= 0)
    .slice(0, MAX_STOCK_OUTS)
    .map((alert) =>
      stockNotification(`out:${alert.articleId}`, 'notifications.item.stockOut', {
        article: alert.name,
      }),
    );
  const others = alerts.totalCount - stockOuts.length;
  return others <= 0
    ? stockOuts
    : [
        ...stockOuts,
        stockNotification(`low:${others}`, 'notifications.item.lowStock', { count: others }),
      ];
}

export function deliveryNotifications(
  failed: readonly FailedDeliveryView[],
  now: Date,
): AppNotification[] {
  return failed.map((order) => ({
    id: `delivery:failed:${order.id}`,
    kind: 'delivery',
    messageKey: 'notifications.item.deliveryFailed',
    params: { reference: order.number, customer: order.customerName },
    route: '/deliveries',
    minutesAgo: minutesSince(order.updatedAt, now),
  }));
}

/** Journée précédente restée ouverte, et journée du jour encore ouverte après 18 h (heure de la boutique). */
export function dayNotifications(state: DayStatusRDto, now: Date): AppNotification[] {
  const notifications: AppNotification[] = [];
  if (state.previousDay && state.previousDayStatus === 'OPEN') {
    notifications.push(
      dayNotification('previous', state.previousDay, 'notifications.item.previousDayOpen'),
    );
  }
  if (state.status === 'OPEN' && businessHour(now) >= CLOSING_HOUR) {
    notifications.push(
      dayNotification('closing', state.businessDate, 'notifications.item.closingDue'),
    );
  }
  return notifications;
}

/** Écarts de clôture qui attendent l'administrateur (JR-09) ; un nouveau compte est signalé de nouveau. */
export function gapNotifications(page: PageResponse<unknown>): AppNotification[] {
  return page.totalCount === 0
    ? []
    : [
        {
          id: `gap:review:${page.totalCount}`,
          kind: 'gap',
          messageKey: 'notifications.item.gapsToReview',
          params: { count: page.totalCount },
          route: '/day/gaps',
          minutesAgo: null,
        },
      ];
}

/** Argent sorti de la caisse aujourd'hui : l'administrateur voit qui l'a saisi et à qui il est remis. */
export function withdrawalNotifications(
  withdrawals: readonly WithdrawalView[],
  now: Date,
): AppNotification[] {
  return withdrawals.map((item) => ({
    id: `cash:withdrawal:${item.id}`,
    kind: 'cash',
    messageKey: 'notifications.item.withdrawal',
    params: {
      amount: formatAriary(item.receivedAmount ?? item.amount),
      beneficiary: item.beneficiary,
      author: item.recordedByName,
    },
    route: '/withdrawals',
    minutesAgo: minutesSince(item.createdAt, now),
  }));
}

/** Argent préparé aux clôtures, à recevoir puis à confirmer (DEP-04). */
export function preparedNotifications(
  withdrawals: readonly WithdrawalView[],
  now: Date,
): AppNotification[] {
  return withdrawals.map((item) => ({
    id: `cash:prepared:${item.id}`,
    kind: 'cash',
    messageKey: 'notifications.item.withdrawalPrepared',
    params: {
      amount: formatAriary(item.amount),
      author: item.recordedByName,
      date: item.businessDate.split('-').reverse().join('/'),
    },
    route: '/withdrawals',
    minutesAgo: minutesSince(item.createdAt, now),
  }));
}

/** Sauvegarde ou deuxième copie arrêtée (SYS-20) : signalée de nouveau chaque jour, même déjà lue. */
export function backupNotifications(status: BackupStatusRDto, now: Date): AppNotification[] {
  const late = (topic: string, messageKey: string, last: string | null): AppNotification => ({
    id: `backup:${topic}:${businessDate(now)}`,
    kind: 'backup',
    messageKey,
    params: { date: last ? formatInstant(last) : '—' },
    route: '/dashboard',
    minutesAgo: null,
  });
  return [
    ...(status.backupLate
      ? [late('late', 'notifications.item.backupLate', status.lastBackupAt)]
      : []),
    ...(status.copyLate ? [late('copy', 'notifications.item.copyLate', status.lastCopyAt)] : []),
  ];
}

function minutesSince(instant: string, now: Date): number {
  return Math.max(0, Math.round((now.getTime() - Date.parse(instant)) / MINUTE_MS));
}

function stockNotification(
  topic: string,
  messageKey: string,
  params: AppNotification['params'],
): AppNotification {
  return {
    id: `stock:${topic}`,
    kind: 'stock',
    messageKey,
    params,
    route: '/stocks',
    minutesAgo: null,
  };
}

function dayNotification(topic: string, date: string, messageKey: string): AppNotification {
  return {
    id: `day:${topic}:${date}`,
    kind: 'day',
    messageKey,
    params: { date: date.split('-').reverse().join('/') },
    route: '/day/close',
    minutesAgo: null,
  };
}

function businessHour(now: Date): number {
  const format = new Intl.DateTimeFormat('en-GB', {
    timeZone: BUSINESS_TIME_ZONE,
    hour: '2-digit',
    hourCycle: 'h23',
  });
  return Number(format.format(now));
}

/** Jour de la boutique `yyyy-MM-dd`. */
function businessDate(now: Date): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: BUSINESS_TIME_ZONE }).format(now);
}

function withdrawals(
  http: HttpClient,
  status: WithdrawalView['status'],
  from: Date,
  to: Date,
): Observable<PageResponse<WithdrawalView>> {
  return http.get<PageResponse<WithdrawalView>>('/api/v1/withdrawals', {
    params: {
      page: 1,
      size: PAGE_SIZE,
      from: businessDate(from),
      to: businessDate(to),
      status,
    },
  });
}

/** Ordre d'affichage : sauvegardes, journée, écarts de clôture, décaissements, livraisons, puis stock. */
export const NOTIFICATION_SOURCES: readonly NotificationSource[] = [
  {
    key: 'backup',
    permissions: ['backups.read'],
    load: (http, now) =>
      http
        .get<BackupStatusRDto>('/api/v1/backups/status')
        .pipe(map((status) => backupNotifications(status, now))),
  },
  {
    key: 'day',
    permissions: ['days.open', 'days.close'],
    load: (http, now) =>
      http
        .get<DayStatusRDto>('/api/v1/days/status')
        .pipe(map((state) => dayNotifications(state, now))),
  },
  {
    key: 'gap',
    permissions: ['days.review-gaps'],
    load: (http) =>
      http
        .get<PageResponse<unknown>>('/api/v1/days/closing/gaps', {
          params: { page: 1, size: 1, status: 'TO_REVIEW' },
        })
        .pipe(map(gapNotifications)),
  },
  {
    key: 'cash',
    permissions: ['withdrawals.read'],
    load: (http, now) =>
      forkJoin([
        withdrawals(http, 'PREPARED', new Date(now.getTime() - PREPARED_DAYS * DAY_MS), now),
        withdrawals(http, 'VALIDATED', now, now),
      ]).pipe(
        map(([prepared, done]) => [
          ...preparedNotifications(prepared.items, now),
          ...withdrawalNotifications(done.items, now),
        ]),
      ),
  },
  {
    key: 'delivery',
    permissions: ['deliveries.read'],
    load: (http, now) =>
      http
        .get<PageResponse<FailedDeliveryView>>('/api/v1/deliveries', {
          params: { page: 1, size: PAGE_SIZE, status: 'FAILED', date: businessDate(now) },
        })
        .pipe(map((page) => deliveryNotifications(page.items, now))),
  },
  {
    key: 'stock',
    permissions: ['stocks.read'],
    load: (http) =>
      http
        .get<PageResponse<StockAlertView>>('/api/v1/stocks/alerts', {
          params: { page: 1, size: PAGE_SIZE },
        })
        .pipe(map(stockNotifications)),
  },
];
