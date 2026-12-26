import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { ExportFormat, ExportService } from '../../../shared/data-access/export-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import {
  WithdrawalCancellationWDto,
  WithdrawalConfirmationWDto,
  WithdrawalCorrectionWDto,
  WithdrawalFilter,
  WithdrawalPeriod,
  WithdrawalQuery,
  WithdrawalRDto,
  WithdrawalSummaryRDto,
  WithdrawalWDto,
} from './withdrawal-models';

/**
 * Décaissements (DEP-02) : `/api/v1/withdrawals`. Réservés à l'administrateur (DEP-03), qui lit, saisit
 * et annule (`withdrawals.read`, `withdrawals.create`, `withdrawals.cancel`), et confirme ceux préparés à la
 * clôture (`withdrawals.confirm`, DEP-04). Le serveur décide.
 */
@Injectable({ providedIn: 'root' })
export class WithdrawalService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly exportService = inject(ExportService);
  private readonly baseUrl = '/api/v1/withdrawals';

  list(query: WithdrawalQuery): Observable<PageResponse<WithdrawalRDto>> {
    return this.http.get<PageResponse<WithdrawalRDto>>(this.baseUrl, {
      params: withFilter(toHttpParams(query), query),
    });
  }

  summary(period: WithdrawalPeriod): Observable<WithdrawalSummaryRDto> {
    return this.http.get<WithdrawalSummaryRDto>(`${this.baseUrl}/summary`, {
      params: withFilter(new HttpParams(), { from: period.from, to: period.to }),
    });
  }

  /** Enregistre le décaissement ; `queued` s'il attend le réseau (rejoué une seule fois, `Idempotency-Key`). */
  record(body: WithdrawalWDto): Observable<SubmitResult<WithdrawalRDto>> {
    return this.outbox.submit<WithdrawalRDto>('POST', this.baseUrl, body);
  }

  /** Confirme un décaissement préparé avec le montant reçu ; en ligne seulement. */
  confirm(id: string, body: WithdrawalConfirmationWDto): Observable<WithdrawalRDto> {
    return this.http.post<WithdrawalRDto>(`${this.baseUrl}/${id}/confirmation`, body);
  }

  /** Corrige le montant reçu d'une remise confirmée (DEP-05), même journée fermée ; en ligne seulement. */
  correct(id: string, body: WithdrawalCorrectionWDto): Observable<WithdrawalRDto> {
    return this.http.post<WithdrawalRDto>(`${this.baseUrl}/${id}/correction`, body);
  }

  /**
   * Annule un décaissement tant que sa journée est ouverte, ou plus tard s'il est encore préparé ; en ligne seulement,
   * la réponse est attendue à l'écran.
   */
  cancel(id: string, body: WithdrawalCancellationWDto): Observable<WithdrawalRDto> {
    return this.http.post<WithdrawalRDto>(`${this.baseUrl}/${id}/cancellation`, body);
  }

  /** Fichier des décaissements effectués de la période : la somme de la colonne « Reçu » est le total affiché. */
  export(format: ExportFormat, filter: WithdrawalFilter): Observable<string> {
    const params = withFilter(new HttpParams().set('sortDirection', 'ASC'), {
      ...filter,
      status: 'VALIDATED',
    });
    return this.exportService.download(this.baseUrl, format, params);
  }
}

function withFilter(params: HttpParams, filter: WithdrawalFilter): HttpParams {
  let result = params;
  for (const key of ['from', 'to', 'status'] as const) {
    const value = filter[key];
    if (value) {
      result = result.set(key, value);
    }
  }
  return result;
}
