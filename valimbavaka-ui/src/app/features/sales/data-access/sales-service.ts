import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import {
  DayPaymentsRDto,
  SaleDayQuery,
  SaleDaySummaryRDto,
  SaleDetailRDto,
  SaleSummaryRDto,
  SalesQuery,
} from './sales-models';

/** Filtres envoyés seulement s'ils sont renseignés. */
const FILTERS = ['date', 'salesChannelId', 'sellerId', 'paymentMethod'] as const;

/**
 * Ventes enregistrées (VTE-07) : `GET /api/v1/sales` (permission `sales.read`), une page de ventes d'un jour, les plus
 * récentes d'abord. L'administrateur et les vendeuses lisent toutes les ventes. L'enregistrement passe par le poste de
 * caisse (`PosService`, VTE-01).
 */
@Injectable({ providedIn: 'root' })
export class SalesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/sales';

  list(query: SalesQuery): Observable<PageResponse<SaleSummaryRDto>> {
    return this.http.get<PageResponse<SaleSummaryRDto>>(this.baseUrl, {
      params: withFilters(toHttpParams(query), query),
    });
  }

  /** Articles vendus un jour donné et vendeuses de ce jour, avec les filtres de la liste. */
  daySummary(query: SaleDayQuery): Observable<SaleDaySummaryRDto> {
    return this.http.get<SaleDaySummaryRDto>(`${this.baseUrl}/day-summary`, {
      params: withFilters(new HttpParams(), query),
    });
  }

  /** Argent du jour par moyen de paiement (VTE-13), prestations du salon et remboursements compris. */
  dayPayments(query: SaleDayQuery): Observable<DayPaymentsRDto> {
    return this.http.get<DayPaymentsRDto>('/api/v1/days/payments', {
      params: withFilters(new HttpParams(), query),
    });
  }

  /**
   * Détail d'une vente (VTE-09) : `GET /api/v1/sales/{id}/detail` (`sales.read`), lignes nommées, promotion, facture et
   * commission avec la règle appliquée. Une vendeuse ne reçoit pas la commission d'une collègue (`null`).
   */
  detail(saleId: string): Observable<SaleDetailRDto> {
    return this.http.get<SaleDetailRDto>(`${this.baseUrl}/${saleId}/detail`);
  }
}

function withFilters(
  params: HttpParams,
  query: SaleDayQuery & Pick<SalesQuery, 'paymentMethod'>,
): HttpParams {
  let result = params;
  for (const key of FILTERS) {
    const value = query[key];
    if (value) {
      result = result.set(key, value);
    }
  }
  return result;
}
