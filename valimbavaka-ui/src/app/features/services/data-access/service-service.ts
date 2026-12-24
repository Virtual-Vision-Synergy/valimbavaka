import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import { StockRDto } from '../../stocks/data-access/stock-models';
import { SalonCatalogService } from './salon-catalog-service';
import { ServicesContextRDto } from './service-models';
import { toSalonProduct, toServiceRow, toTreatment } from './service-record-mapping';
import { ServiceRecordService } from './service-record-service';
import { allPages } from '../../../shared/data-access/all-pages';

const BY_NAME = { sortBy: 'name', sortDirection: 'ASC' } as const;
const NEWEST_FIRST = { sortBy: 'createdAt', sortDirection: 'DESC' } as const;

/**
 * Salon : lit l'API : services actifs du catalogue, stock salon de chaque article actif (SRV-02) et prestations du
 * jour du compte connecté, filtrées par le serveur (SRV-03). Les sorties shooting passent par
 * `ShootingService` (SHO-01 à SHO-03).
 */
@Injectable({ providedIn: 'root' })
export class SalonService {
  private readonly http = inject(HttpClient);
  private readonly catalog = inject(SalonCatalogService);
  private readonly records = inject(ServiceRecordService);

  context(): Observable<ServicesContextRDto> {
    return forkJoin({
      services: allPages({ ...BY_NAME, active: true }, (query) => this.catalog.list(query)),
      stocks: allPages(BY_NAME, (query) =>
        this.http.get<PageResponse<StockRDto>>('/api/v1/stocks', { params: toHttpParams(query) }),
      ),
      records: allPages(NEWEST_FIRST, (query) => this.records.mine(query)),
    }).pipe(
      map(({ services, stocks, records }) => {
        const products = stocks.items.map(toSalonProduct);
        const units = new Map(products.map((product) => [product.id, product.unit]));
        const known = new Set(units.keys());
        return {
          treatments: services.items.map((service) => toTreatment(service, known)),
          products,
          today: records.items.map((record) => toServiceRow(record, units)),
        };
      }),
    );
  }
}
