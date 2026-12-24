import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { PageResponse } from '../../../shared/models/page-response';
import { ClosingGapEntryRDto, ClosingGapFilter, ClosingGapReviewWDto } from './closing-gap-models';

/** Écarts trouvés par les clôtures et décision de l'administrateur (JR-09, `days.review-gaps`). */
@Injectable({ providedIn: 'root' })
export class ClosingGapService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/days/closing/gaps';

  list(filter: ClosingGapFilter): Observable<PageResponse<ClosingGapEntryRDto>> {
    let params = new HttpParams().set('page', filter.page).set('size', filter.size);
    for (const key of ['status', 'from', 'to'] as const) {
      const value = filter[key];
      params = value ? params.set(key, value) : params;
    }
    return this.http.get<PageResponse<ClosingGapEntryRDto>>(this.baseUrl, { params });
  }

  review(id: string, body: ClosingGapReviewWDto): Observable<ClosingGapEntryRDto> {
    return this.http.put<ClosingGapEntryRDto>(`${this.baseUrl}/${id}/review`, body);
  }
}
