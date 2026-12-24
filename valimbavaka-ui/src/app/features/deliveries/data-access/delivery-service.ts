import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { AuthStore } from '../../../core/auth/auth-store';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { PageResponse } from '../../../shared/models/page-response';
import { SaleFormRDto, SalePromotionRDto } from '../../pos/data-access/pos-models';
import { businessToday, toBoard, toDriverRound } from './delivery-mapping';
import { withQueuedActions } from './delivery-queue';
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

/** Taille de page maximale du serveur : une journée tient sur une page. */
const MAX_PAGE_SIZE = 100;

/** Une journée sur une page, dans l'ordre des arrêts (ou des jours, pour la tournée et ses retards). */
function dayParams(day: string, sortBy: 'stopNumber' | 'scheduledDate'): HttpParams {
  return new HttpParams()
    .set('date', day)
    .set('page', 1)
    .set('size', MAX_PAGE_SIZE)
    .set('sortBy', sortBy)
    .set('sortDirection', 'ASC');
}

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
   * livreur ; un jour passé donne l'historique de ce jour (LIV-06). Aujourd'hui, les commandes non terminées des
   * jours précédents y figurent aussi (`/round`, LIV-09).
   */
  board(day: string = businessToday()): Observable<DeliveryBoardRDto> {
    const today = day === businessToday();
    return forkJoin({
      orders: this.http.get<PageResponse<DeliveryOrderRDto>>(
        today ? `${this.baseUrl}/round` : this.baseUrl,
        { params: dayParams(day, today ? 'scheduledDate' : 'stopNumber') },
      ),
      drivers: this.drivers(),
    }).pipe(map(({ orders, drivers }) => toBoard(orders.items, drivers)));
  }

  /**
   * Tournée du jour du livreur connecté (LIV-02) : ses commandes, arrêt par arrêt, avec celles des jours précédents
   * encore à faire ou terminées ce jour (LIV-09). Le serveur limite déjà un
   * livreur à ses commandes ; `driverId` évite qu'un administrateur voie toutes les tournées mélangées.
   */
  myRound(day: string = businessToday()): Observable<DriverRoundRDto> {
    const user = this.authStore.currentUser();
    const driver = {
      id: user?.id ?? '',
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
    };
    const params = dayParams(day, 'scheduledDate').set('driverId', driver.id);
    return this.http
      .get<PageResponse<DeliveryOrderRDto>>(`${this.baseUrl}/round`, { params })
      .pipe(map((page) => this.withQueue(toDriverRound(page.items, driver, day))));
  }

  /** Les saisies encore en file (LIV-08) sont reportées sur la tournée lue : le serveur ne les connaît pas. */
  private withQueue(round: DriverRoundRDto): DriverRoundRDto {
    return { ...round, stops: withQueuedActions(round.stops, this.outbox.pending()) };
  }

  /** Historique d'une commande (LIV-06) : ses lignes du journal, de la plus ancienne à la plus récente. */
  history(orderId: string): Observable<DeliveryEventRDto[]> {
    const params = new HttpParams().set('page', 1).set('size', MAX_PAGE_SIZE);
    return this.http
      .get<PageResponse<DeliveryEventRDto>>(`${this.baseUrl}/${orderId}/history`, { params })
      .pipe(map((page) => page.items));
  }

  /** Livreurs actifs proposés à l'affectation, par prénom (`deliveries.create`). */
  drivers(): Observable<DeliveryDriverRDto[]> {
    const params = new HttpParams().set('page', 1).set('size', MAX_PAGE_SIZE);
    return this.http
      .get<PageResponse<DeliveryDriverRDto>>(`${this.baseUrl}/drivers`, { params })
      .pipe(map((page) => page.items));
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
    return paymentMethod
      ? this.outbox.submit<DeliveryOrderRDto>('POST', url, { paymentMethod })
      : this.outbox.submit<DeliveryOrderRDto>('POST', url);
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
      `${this.orderUrl(deliveryId)}/failure`,
      body,
    );
  }

  /**
   * Annule la dernière action, livrée ou échec (LIV-05), pendant 5 minutes : la commande retrouve son statut
   * d'avant, la vente ou le retour de stock est annulé ; `queued` si l'annulation attend le réseau.
   */
  undoLastAction(deliveryId: string): Observable<SubmitResult<DeliveryOrderRDto>> {
    return this.outbox.submit<DeliveryOrderRDto>('POST', `${this.orderUrl(deliveryId)}/undo`);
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

  private orderUrl(orderId: string): string {
    return `${this.baseUrl}/${encodeURIComponent(orderId)}`;
  }
}
