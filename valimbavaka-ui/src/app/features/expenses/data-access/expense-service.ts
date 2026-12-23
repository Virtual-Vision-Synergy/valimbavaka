import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { ExportFormat, ExportService } from '../../../shared/data-access/export-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import {
  ExpenseCancellationWDto,
  ExpenseFilter,
  ExpensePeriod,
  ExpenseQuery,
  ExpenseRDto,
  ExpenseSummaryRDto,
  ExpenseWDto,
} from './expense-models';

/**
 * Dépenses internes (DEP-01) : `/api/v1/expenses`. L'administrateur et les vendeuses lisent et saisissent
 * (`expenses.read`, `expenses.create`) ; seul l'administrateur annule (`expenses.cancel`). Le serveur décide.
 */
@Injectable({ providedIn: 'root' })
export class ExpenseService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly exportService = inject(ExportService);
  private readonly baseUrl = '/api/v1/expenses';

  list(query: ExpenseQuery): Observable<PageResponse<ExpenseRDto>> {
    return this.http.get<PageResponse<ExpenseRDto>>(this.baseUrl, {
      params: withFilter(toHttpParams(query), query),
    });
  }

  summary(period: ExpensePeriod): Observable<ExpenseSummaryRDto> {
    return this.http.get<ExpenseSummaryRDto>(`${this.baseUrl}/summary`, {
      params: withFilter(new HttpParams(), { from: period.from, to: period.to }),
    });
  }

  /** Enregistre la dépense ; `queued` si elle attend le réseau (rejouée une seule fois, `Idempotency-Key`). */
  record(body: ExpenseWDto): Observable<SubmitResult<ExpenseRDto>> {
    return this.outbox.submit<ExpenseRDto>('POST', this.baseUrl, body);
  }

  /** Annule une dépense tant que sa journée est ouverte ; en ligne seulement, la réponse est attendue à l'écran. */
  cancel(id: string, body: ExpenseCancellationWDto): Observable<ExpenseRDto> {
    return this.http.post<ExpenseRDto>(`${this.baseUrl}/${id}/cancellation`, body);
  }

  /** Fichier de la période sans les dépenses annulées : la somme de la colonne « Montant » est le total affiché. */
  export(format: ExportFormat, filter: ExpenseFilter): Observable<string> {
    const params = withFilter(new HttpParams().set('sortDirection', 'ASC'), {
      ...filter,
      status: 'VALIDATED',
    });
    return this.exportService.download(this.baseUrl, format, params);
  }
}

function withFilter(params: HttpParams, filter: ExpenseFilter): HttpParams {
  let result = params;
  for (const key of ['from', 'to', 'category', 'status'] as const) {
    const value = filter[key];
    if (value) {
      result = result.set(key, value);
    }
  }
  return result;
}
