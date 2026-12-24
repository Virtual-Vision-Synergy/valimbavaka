import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageQuery, PageResponse } from '../../../shared/models/page-response';
import {
  ArticleExportQuery,
  ArticleImportRDto,
  ArticleListQuery,
  ArticleOverviewRDto,
  ArticleRDto,
  ArticleRangeChangeRDto,
  ArticleRangeChangeWDto,
  ArticleStatusWDto,
  ArticleWDto,
  ImportConflictMode,
  ProductionUsage,
  SellableArticleCountRDto,
} from './article-models';
import { StockMovementRDto } from '../../stocks/data-access/stock-models';

/**
 * Pas de suppression : un article se désactive (JNL-02). Lectures par `HttpClient`, écritures par la file
 * hors ligne (`OutboxService`, SYS-07) : `queued` vaut vrai si la saisie attend le réseau.
 */
@Injectable({ providedIn: 'root' })
export class ArticleService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly baseUrl = '/api/v1/articles';

  /** Les critères ne sont envoyés que s'ils sont choisis : sans critère, tous les articles. */
  list(query: ArticleListQuery): Observable<PageResponse<ArticleRDto>> {
    const params = withCriteria(toHttpParams(query), query);
    return this.http.get<PageResponse<ArticleRDto>>(this.baseUrl, { params });
  }

  /** Fichier xlsx de la liste (ART-08, administrateur) : mêmes critères que la liste, jamais le coût d'achat. */
  exportList(query: ArticleExportQuery): Observable<HttpResponse<Blob>> {
    let params = new HttpParams();
    if (query.search) {
      params = params.set('search', query.search);
    }
    if (query.ids?.length) {
      params = params.set('ids', query.ids.join(','));
    }
    return this.http.get(`${this.baseUrl}/exportable/export`, {
      params: withCriteria(params, query),
      observe: 'response',
      responseType: 'blob',
    });
  }

  /** Articles actifs utilisables en production (ART-04) : le serveur filtre par type, le client n'en décide pas. */
  listForProduction(
    usage: ProductionUsage,
    query: PageQuery,
  ): Observable<PageResponse<ArticleRDto>> {
    const params = toHttpParams(query).set('usage', usage);
    return this.http.get<PageResponse<ArticleRDto>>(`${this.baseUrl}/production`, { params });
  }

  getById(id: string): Observable<ArticleRDto> {
    return this.http.get<ArticleRDto>(`${this.baseUrl}/${id}`);
  }

  /** Fiche 360° (ART-06) : identité, stock par emplacement, promotions actives, lots et derniers mouvements. */
  overview(id: string): Observable<ArticleOverviewRDto> {
    return this.http.get<ArticleOverviewRDto>(`${this.baseUrl}/${id}/overview`);
  }

  /** Mouvements de stock d'un article, le plus récent d'abord (`articles.read`, SYS-15). */
  movements(id: string, query: PageQuery): Observable<PageResponse<StockMovementRDto>> {
    return this.http.get<PageResponse<StockMovementRDto>>(`${this.baseUrl}/${id}/movements`, {
      params: toHttpParams(query),
    });
  }

  create(body: ArticleWDto): Observable<SubmitResult<ArticleRDto>> {
    return this.outbox.submit<ArticleRDto>('POST', this.baseUrl, body);
  }

  update(id: string, body: ArticleWDto): Observable<SubmitResult<ArticleRDto>> {
    return this.outbox.submit<ArticleRDto>('PUT', `${this.baseUrl}/${id}`, body);
  }

  /** Coût d'achat seul (STK-07) : le reste de la fiche ne change pas. */
  changeCost(id: string, cost: number): Observable<SubmitResult<ArticleRDto>> {
    return this.outbox.submit<ArticleRDto>('PATCH', `${this.baseUrl}/${id}/cost`, { cost });
  }

  setActive(id: string, active: boolean): Observable<SubmitResult<ArticleRDto>> {
    const body: ArticleStatusWDto = { active };
    return this.outbox.submit<ArticleRDto>('PATCH', `${this.baseUrl}/${id}/status`, body);
  }

  /** Change la gamme de plusieurs produits finis en une fois, tous ou aucun (ART-05). */
  changeRange(body: ArticleRangeChangeWDto): Observable<SubmitResult<ArticleRangeChangeRDto>> {
    return this.outbox.submit<ArticleRangeChangeRDto>('PATCH', `${this.baseUrl}/range`, body);
  }

  /** Nombre de produits finis actifs, au total et par gamme (PRO-01). */
  sellableCounts(): Observable<SellableArticleCountRDto> {
    return this.http.get<SellableArticleCountRDto>(`${this.baseUrl}/sellable-counts`);
  }

  /**
   * Import CSV en masse (ART-07), en ligne uniquement : un fichier ne passe pas par la file hors ligne.
   * `onlyRows` (numéros de ligne dès 1) limite l'envoi aux lignes en conflit que l'on veut écraser.
   */
  importFile(
    file: File,
    mode: ImportConflictMode,
    onlyRows: readonly number[] = [],
  ): Observable<ArticleImportRDto> {
    const form = new FormData();
    form.append('file', file);
    let params = new HttpParams().set('onConflict', mode);
    if (onlyRows.length > 0) {
      params = params.set('onlyRows', onlyRows.join(','));
    }
    return this.http.post<ArticleImportRDto>(`${this.baseUrl}/import`, form, { params });
  }
}

function withCriteria(params: HttpParams, query: ArticleExportQuery): HttpParams {
  let result = params;
  for (const key of ['type', 'rangeId', 'supplierId'] as const) {
    const value = query[key];
    if (value) {
      result = result.set(key, value);
    }
  }
  return query.active === undefined ? result : result.set('active', query.active);
}
