import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, tap, throwError } from 'rxjs';
import { AuthStore } from '../../../core/auth/auth-store';
import { isServerUnreachable } from '../../../core/http/problem-detail';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { PageQuery, PageResponse } from '../../../shared/models/page-response';
import { SaleFormRDto, SalePromotionRDto } from '../../pos/data-access/pos-models';
import { businessToday, toBoard, toDriverRound } from './delivery-mapping';
import { withQueuedActions } from './delivery-queue';
import { RoundMemory } from './round-memory';
import {
  DeliveryBoardRDto,
  DeliveryCancellationWDto,
  DeliveryDriverRDto,
  DeliveryEventRDto,
  DeliveryFailureWDto,
  DeliveryOrderRDto,
  DeliveryOrderUpdateWDto,
  DeliveryOrderWDto,
  DeliveryPayment,
  DeliveryStatusWDto,
  DriverRoundRDto,
} from './delivery-models';
import { allPages } from '../../../shared/data-access/all-pages';

const BY_STOP = { sortBy: 'stopNumber', sortDirection: 'ASC' } as const;
/** La tournée d'aujourd'hui mêle les retards des jours précédents : le jour prévu passe d'abord. */
const BY_DAY = { sortBy: 'scheduledDate', sortDirection: 'ASC' } as const;

/**
 * Livraisons. Le tableau d'un jour lit `GET /api/v1/deliveries?date=` et la liste des livreurs, l'historique d'une
 * commande `GET /api/v1/deliveries/{id}/history` (LIV-06) ; la création (LIV-01), le marquage « livrée » (LIV-03) et
 * l'échec (LIV-04) passent par la file hors ligne (`OutboxService`, SYS-07) ; la tournée du livreur (LIV-02) lit
 * ses commandes du jour.
 */
@Injectable({ providedIn: 'root' })
export class DeliveryService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly authStore = inject(AuthStore);
  private readonly memory = inject(RoundMemory);
  private readonly baseUrl = '/api/v1/deliveries';

  /**
   * Commandes d'un jour (Antananarivo, aujourd'hui par défaut) dans l'ordre des arrêts, regroupées par tournée de
   * livreur ; un jour passé donne l'historique de ce jour (LIV-06). Aujourd'hui, les commandes non terminées des
   * jours précédents y figurent aussi (`/round`, LIV-09).
   */
  board(day: string = businessToday()): Observable<DeliveryBoardRDto> {
    const today = day === businessToday();
    return forkJoin({
      orders: today ? this.roundOf(day) : this.ordersOf(day),
      drivers: this.drivers(),
    }).pipe(map(({ orders, drivers }) => toBoard(orders, drivers)));
  }

  /**
   * Tournée du jour du livreur connecté (LIV-02) : ses commandes, arrêt par arrêt, avec celles des jours précédents
   * encore à faire ou terminées ce jour (LIV-09). Le serveur limite déjà un
   * livreur à ses commandes ; `driverId` évite qu'un administrateur voie toutes les tournées mélangées. Serveur
   * injoignable : la dernière tournée reçue, marquée `lastKnownAt` (AUTH-05).
   */
  myRound(day: string = businessToday()): Observable<DriverRoundRDto> {
    const user = this.authStore.currentUser();
    const driver = {
      id: user?.id ?? '',
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
    };
    return this.roundOf(day, driver.id).pipe(
      map((orders) => toDriverRound(orders, driver, day)),
      tap((round) => this.memory.keep(driver.id, round)),
      catchError((error: unknown) => {
        const known = isServerUnreachable(error) ? this.memory.recall(driver.id, day) : null;
        return known ? of(known) : throwError(() => error);
      }),
      map((round) => this.withQueue(round)),
    );
  }

  /** Toutes les commandes d'un jour, dans l'ordre des arrêts. */
  private ordersOf(day: string): Observable<readonly DeliveryOrderRDto[]> {
    const filter = new HttpParams({ fromObject: { date: day } });
    return this.readAll<DeliveryOrderRDto>(this.baseUrl, BY_STOP, filter);
  }

  /** La tournée d'un jour avec ses retards (LIV-09) ; `driverId` la limite à un livreur. */
  private roundOf(day: string, driverId?: string): Observable<readonly DeliveryOrderRDto[]> {
    const filter = new HttpParams({ fromObject: { date: day, ...(driverId && { driverId }) } });
    return this.readAll<DeliveryOrderRDto>(`${this.baseUrl}/round`, BY_DAY, filter);
  }

  private readAll<T>(
    url: string,
    sort: Pick<PageQuery, 'sortBy' | 'sortDirection'> = {},
    filter = new HttpParams(),
  ): Observable<T[]> {
    return allPages(sort, (query) =>
      this.http.get<PageResponse<T>>(url, {
        params: filter.appendAll({ ...query }),
      }),
    ).pipe(map((page) => page.items));
  }

  /** Les saisies encore en file (LIV-08) sont reportées sur la tournée lue : le serveur ne les connaît pas. */
  private withQueue(round: DriverRoundRDto): DriverRoundRDto {
    return { ...round, stops: withQueuedActions(round.stops, this.outbox.pending()) };
  }

  /** Historique d'une commande (LIV-06) : ses lignes du journal, de la plus ancienne à la plus récente. */
  history(orderId: string): Observable<DeliveryEventRDto[]> {
    return this.readAll<DeliveryEventRDto>(`${this.baseUrl}/${orderId}/history`);
  }

  /** Livreurs actifs proposés à l'affectation, par prénom (`deliveries.create`). */
  drivers(): Observable<DeliveryDriverRDto[]> {
    return this.readAll<DeliveryDriverRDto>(`${this.baseUrl}/drivers`);
  }

  /**
   * Promotions automatiques du jour ouvertes au canal Livraison (PRO-02), pour l'estimation du formulaire : lues sur
   * le formulaire de vente (`sales.create`, administrateur et vendeuse comme `deliveries.create`).
   */
  promotions(): Observable<SalePromotionRDto[]> {
    return this.http.get<SaleFormRDto>('/api/v1/sales/form').pipe(
      map((form) => {
        const channelId = form.channels.find((channel) => channel.code === 'DELIVERY')?.id;
        return form.promotions.filter(
          (promotion) => channelId !== undefined && promotion.channelIds.includes(channelId),
        );
      }),
    );
  }

  /** Crée la commande (statut `TO_PREPARE`, ajoutée en fin de tournée) ; `queued` si elle attend le réseau. */
  create(body: DeliveryOrderWDto): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.outbox.submit<DeliveryOrderRDto>('POST', this.baseUrl, body);
  }

  /** Modifie une commande à préparer (LIV-09, `deliveries.update`) : livreur, jour, adresse et téléphone. */
  updateOrder(orderId: string, body: DeliveryOrderUpdateWDto): Observable<DeliveryOrderRDto> {
    return this.http.put<DeliveryOrderRDto>(this.orderUrl(orderId), body);
  }

  /** Annule une commande à préparer avec son motif (LIV-09, `deliveries.cancel`). */
  cancelOrder(orderId: string, body: DeliveryCancellationWDto): Observable<DeliveryOrderRDto> {
    return this.http.post<DeliveryOrderRDto>(`${this.orderUrl(orderId)}/cancel`, body);
  }

  /**
   * Marque la livraison livrée (LIV-03), avec la façon dont le client a payé (LIV-09) : la commande passe `DELIVERED`
   * et devient une vente canal Livraison ; `queued` si elle attend le réseau (rejouée une seule fois grâce à
   * `Idempotency-Key`).
   */
  markDelivered(
    deliveryId: string,
    paymentMethod?: DeliveryPayment,
  ): Observable<SubmitResult<DeliveryOrderRDto>> {
    const url = `${this.orderUrl(deliveryId)}/deliver`;
    return this.remembered(
      paymentMethod
        ? this.outbox.submit<DeliveryOrderRDto>('POST', url, { paymentMethod })
        : this.outbox.submit<DeliveryOrderRDto>('POST', url),
    );
  }

  /**
   * Signale l'échec (LIV-04) : la commande passe `FAILED` et ses articles reviennent de la livraison à
   * l'entrepôt ; `queued` si l'échec attend le réseau (rejoué une seule fois grâce à `Idempotency-Key`).
   */
  reportFailure(
    deliveryId: string,
    body: DeliveryFailureWDto,
  ): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.remembered(
      this.outbox.submit<DeliveryOrderRDto>('POST', `${this.orderUrl(deliveryId)}/failure`, body),
    );
  }

  /**
   * Annule la dernière action, livrée ou échec (LIV-05), pendant 5 minutes : la commande retrouve son statut
   * d'avant, la vente ou le retour de stock est annulé ; `queued` si l'annulation attend le réseau.
   */
  undoLastAction(deliveryId: string): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.remembered(
      this.outbox.submit<DeliveryOrderRDto>('POST', `${this.orderUrl(deliveryId)}/undo`),
    );
  }

  /** Saisie du livreur : « livrée » (LIV-03) et l'échec (LIV-04) partent vers l'API par la file hors ligne. */
  updateStatus(deliveryId: string, change: DeliveryStatusWDto): Observable<string> {
    if (change.status === 'DELIVERED') {
      return this.markDelivered(deliveryId, change.paymentMethod).pipe(map(() => deliveryId));
    }
    const reason = change.failureReason ?? 'OTHER';
    const body: DeliveryFailureWDto =
      change.goodsLeft === undefined
        ? { reason, note: change.note }
        : { reason, note: change.note, goodsLeft: change.goodsLeft };
    return this.reportFailure(deliveryId, body).pipe(map(() => deliveryId));
  }

  /** Action enregistrée par le serveur : la tournée gardée la connaît aussi. En file, la file la reporte elle-même. */
  private remembered(
    action: Observable<SubmitResult<DeliveryOrderRDto>>,
  ): Observable<SubmitResult<DeliveryOrderRDto>> {
    return action.pipe(tap(({ body }) => body && this.memory.update(body)));
  }

  private orderUrl(orderId: string): string {
    return `${this.baseUrl}/${encodeURIComponent(orderId)}`;
  }
}
