import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageResponse } from '../../../shared/models/page-response';
import { ArticleService } from '../../article/data-access/article-service';
import { ReferentialService } from '../../referential/data-access/referential-service';
import {
  PromotionContext,
  PromotionDraft,
  PromotionListQuery,
  PromotionRDto,
  PromotionReferences,
} from './promotion-models';
import { toPromotionWDto, toScopes } from './promotion-request';

/**
 * Promotions. Les lectures (liste paginée filtrée par statut, fiche) passent par `HttpClient` (PRO-04) ;
 * la création passe par `POST /api/v1/promotions` via la file hors ligne (SYS-07).
 */
@Injectable({ providedIn: 'root' })
export class PromotionService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly articles = inject(ArticleService);
  private readonly referentials = inject(ReferentialService);
  private readonly baseUrl = '/api/v1/promotions';

  /** Le statut n'est envoyé que s'il est choisi : sans statut, toutes les promotions. */
  list(query: PromotionListQuery): Observable<PageResponse<PromotionRDto>> {
    const params = toHttpParams(query);
    return this.http.get<PageResponse<PromotionRDto>>(this.baseUrl, {
      params: query.status ? params.set('status', query.status) : params,
    });
  }

  getById(id: string): Observable<PromotionRDto> {
    return this.http.get<PromotionRDto>(`${this.baseUrl}/${id}`);
  }

  /**
   * Référentiels du formulaire et de la fiche (gammes, canaux) et choix du périmètre avec le nombre de produits
   * compté par le serveur ; sans ce compte, le formulaire reste utilisable et n'affiche aucun nombre.
   */
  context(): Observable<PromotionContext> {
    return forkJoin({
      counts: this.articles.sellableCounts().pipe(catchError(() => of(null))),
      ranges: this.referentials.listProductRanges(),
      channels: this.referentials.listSalesChannels(),
    }).pipe(
      map(({ counts, ranges, channels }) => ({
        scopes: toScopes(ranges, counts),
        ranges,
        channels,
      })),
    );
  }

  /** `queued` vaut vrai si la saisie attend le réseau ; sinon `body` porte la promotion créée. */
  create(
    draft: PromotionDraft,
    refs: PromotionReferences,
  ): Observable<SubmitResult<PromotionRDto>> {
    return this.outbox.submit<PromotionRDto>('POST', this.baseUrl, toPromotionWDto(draft, refs));
  }
}
