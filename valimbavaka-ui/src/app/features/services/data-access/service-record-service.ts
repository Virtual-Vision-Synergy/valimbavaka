import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import {
  ServiceCancellationWDto,
  ServiceRecordDayQuery,
  ServiceRecordListQuery,
  ServiceRecordRDto,
  ServiceRecordWDto,
} from './service-record-models';

/**
 * Prestations salon (SRV-02) : l'enregistrement déduit les produits consommés du stock salon côté serveur. Lecture
 * avec `services.read` (dont l'historique du jour du compte connecté, SRV-03), enregistrement avec
 * `service-records.create` ; pas de modification ni de suppression, seulement une annulation motivée (SRV-05).
 * L'écriture passe par la file hors ligne (`OutboxService`, SYS-07) : `queued` vaut vrai si elle attend le réseau.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRecordService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly baseUrl = '/api/v1/service-records';

  /** Toutes les vendeuses, annulées comprises, les plus récentes d'abord ; `date` = un seul jour (SRV-05). */
  list(query: ServiceRecordListQuery): Observable<PageResponse<ServiceRecordRDto>> {
    return this.http.get<PageResponse<ServiceRecordRDto>>(this.baseUrl, {
      params: dayParams(query),
    });
  }

  /** Prestations du compte connecté sur un jour (aujourd'hui par défaut), les plus récentes d'abord (SRV-03). */
  mine(query: ServiceRecordDayQuery): Observable<PageResponse<ServiceRecordRDto>> {
    return this.http.get<PageResponse<ServiceRecordRDto>>(`${this.baseUrl}/mine`, {
      params: dayParams(query),
    });
  }

  getById(id: string): Observable<ServiceRecordRDto> {
    return this.http.get<ServiceRecordRDto>(`${this.baseUrl}/${id}`);
  }

  create(body: ServiceRecordWDto): Observable<SubmitResult<ServiceRecordRDto>> {
    return this.outbox.submit<ServiceRecordRDto>('POST', this.baseUrl, body);
  }

  /**
   * Annulation motivée (SRV-05, `service-records.cancel`) : hors file hors ligne, l'administrateur doit savoir tout
   * de suite si la journée est déjà clôturée.
   */
  cancel(id: string, body: ServiceCancellationWDto): Observable<ServiceRecordRDto> {
    return this.http.post<ServiceRecordRDto>(`${this.baseUrl}/${id}/cancellation`, body);
  }
}

function dayParams(query: ServiceRecordListQuery): HttpParams {
  const params = toHttpParams(query);
  return query.date ? params.set('date', query.date) : params;
}
