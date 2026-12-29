import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { allPages } from '../../../shared/data-access/all-pages';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import { CommissionRDto } from './commission-models';

/** Commissions validées, puis annulées avec leur vente (COM-08), réservées à l'administrateur. */
@Injectable({ providedIn: 'root' })
export class CommissionRecoveryService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/commissions';

  /** Toutes celles qui restent à régler, quel que soit leur mois (`commissions.read-all`). */
  toRecover(): Observable<CommissionRDto[]> {
    return allPages({}, (query) =>
      this.http.get<PageResponse<CommissionRDto>>(`${this.baseUrl}/to-recover`, {
        params: toHttpParams(query),
      }),
    ).pipe(map((page) => page.items));
  }

  /** Déclare la commission réglée avec la vendeuse (`commissions.validate`). */
  settle(commissionId: string): Observable<CommissionRDto> {
    return this.http.post<CommissionRDto>(
      `${this.baseUrl}/${encodeURIComponent(commissionId)}/settlement`,
      null,
    );
  }
}
