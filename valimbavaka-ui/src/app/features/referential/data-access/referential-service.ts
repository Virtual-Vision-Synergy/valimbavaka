import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of, tap, throwError } from 'rxjs';
import { isServerUnreachable } from '../../../core/http/problem-detail';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import { ProductRangeRDto, SalesChannelRDto, StockLocationRDto } from './referential-models';

/** Référentiels courts : une seule page, triée par libellé. */
const ALL_ITEMS = { page: 1, size: 100, sortBy: 'label' } as const;

@Injectable({ providedIn: 'root' })
export class ReferentialService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1';
  /** Derniers emplacements reçus : une dépense se saisit aussi pendant une coupure (AUTH-05). */
  private lastStockLocations: StockLocationRDto[] | null = null;

  listSalesChannels(): Observable<SalesChannelRDto[]> {
    return this.listAll<SalesChannelRDto>('sales-channels');
  }

  listProductRanges(): Observable<ProductRangeRDto[]> {
    return this.listAll<ProductRangeRDto>('product-ranges');
  }

  /** Serveur injoignable : les derniers emplacements reçus, s'il y en a. */
  listStockLocations(): Observable<StockLocationRDto[]> {
    return this.listAll<StockLocationRDto>('stock-locations').pipe(
      tap((locations) => (this.lastStockLocations = locations)),
      catchError((error: unknown) =>
        this.lastStockLocations && isServerUnreachable(error)
          ? of(this.lastStockLocations)
          : throwError(() => error),
      ),
    );
  }

  private listAll<T>(resource: string): Observable<T[]> {
    return this.http
      .get<PageResponse<T>>(`${this.baseUrl}/${resource}`, { params: toHttpParams(ALL_ITEMS) })
      .pipe(map((page) => page.items));
  }
}
