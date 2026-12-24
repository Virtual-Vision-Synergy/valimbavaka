import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { AuthStore } from '../../../core/auth/auth-store';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { PageQuery, PageResponse } from '../../../shared/models/page-response';
import { SaleFormRDto, SalePromotionRDto } from '../../pos/data-access/pos-models';
import { businessToday, toBoard, toDriverRound } from './delivery-mapping';
import { withQueuedActions } from './delivery-queue';
import {
  DeliveryBoardRDto,
  DeliveryDriverRDto,
  DeliveryEventRDto,
  DeliveryFailureWDto,
  DeliveryOrderRDto,
  DeliveryOrderWDto,
  DeliveryStatusWDto,
  DriverRoundRDto,
} from './delivery-models';
import { allPages } from '../../../shared/data-access/all-pages';

const BY_STOP = { sortBy: 'stopNumber', sortDirection: 'ASC' } as const;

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
  private readonly baseUrl = '/api/v1/deliveries';

  /**
   * Commandes d'un jour (Antananarivo, aujourd'hui par défaut) dans l'ordre des arrêts, regroupées par tournée de
   * livreur ; un jour passé donne l'historique de ce jour (LIV-06).
   */
  board(day: string = businessToday()): Observable<DeliveryBoardRDto> {
    return forkJoin({
      orders: this.ordersOf(day),
      drivers: this.drivers(),
    }).pipe(map(({ orders, drivers }) => toBoard(orders, drivers)));
  }

  /**
   * Tournée du jour du livreur connecté (LIV-02) : ses commandes, arrêt par arrêt. Le serveur limite déjà un
   * livreur à ses commandes ; `driverId` évite qu'un administrateur voie toutes les tournées mélangées.
   */
  myRound(day: string = businessToday()): Observable<DriverRoundRDto> {
    const user = this.authStore.currentUser();
    const driver = {
      id: user?.id ?? '',
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
    };
    return this.ordersOf(day, driver.id).pipe(
      map((orders) => this.withQueue(toDriverRound(orders, driver, day))),
    );
  }

  /** Toutes les commandes d'un jour, dans l'ordre des arrêts ; `driverId` les limite à un livreur. */
  private ordersOf(day: string, driverId?: string): Observable<readonly DeliveryOrderRDto[]> {
    const filter = new HttpParams({ fromObject: { date: day, ...(driverId && { driverId }) } });
    return this.readAll<DeliveryOrderRDto>(this.baseUrl, BY_STOP, filter);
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

  /**
   * Marque la livraison livrée d'un geste, sans saisie (LIV-03) : la commande passe `DELIVERED` et devient une
   * vente canal Livraison ; `queued` si elle attend le réseau (rejouée une seule fois grâce à `Idempotency-Key`).
   */
  markDelivered(deliveryId: string): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.outbox.submit<DeliveryOrderRDto>(
      'POST',
      `${this.baseUrl}/${encodeURIComponent(deliveryId)}/deliver`,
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
    return this.outbox.submit<DeliveryOrderRDto>(
      'POST',
      `${this.baseUrl}/${encodeURIComponent(deliveryId)}/failure`,
      body,
    );
  }

  /**
   * Annule la dernière action, livrée ou échec (LIV-05), pendant 5 minutes : la commande retrouve son statut
   * d'avant, la vente ou le retour de stock est annulé ; `queued` si l'annulation attend le réseau.
   */
  undoLastAction(deliveryId: string): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.outbox.submit<DeliveryOrderRDto>(
      'POST',
      `${this.baseUrl}/${encodeURIComponent(deliveryId)}/undo`,
    );
  }

  /** Saisie du livreur : « livrée » (LIV-03) et l'échec (LIV-04) partent vers l'API par la file hors ligne. */
  updateStatus(deliveryId: string, change: DeliveryStatusWDto): Observable<string> {
    if (change.status === 'DELIVERED') {
      return this.markDelivered(deliveryId).pipe(map(() => deliveryId));
    }
    const body = { reason: change.failureReason ?? 'OTHER', note: change.note };
    return this.reportFailure(deliveryId, body).pipe(map(() => deliveryId));
  }
}
