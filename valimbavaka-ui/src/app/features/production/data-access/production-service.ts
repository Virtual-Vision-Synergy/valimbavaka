import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { OutboxService } from '../../../core/offline/outbox-service';
import { toHttpParams } from '../../../shared/models/http-params';
import { PageQuery, PageResponse } from '../../../shared/models/page-response';
import { ArticleService } from '../../article/data-access/article-service';
import { StockRDto } from '../../stocks/data-access/stock-models';
import {
  toBatchWDto,
  toKpis,
  toLot,
  toLotCost,
  toMaterial,
  toOperator,
  toProducible,
} from './production-mapping';
import {
  LotCostRDto,
  LotRDto,
  LotWDto,
  OperatorOption,
  ProducibleArticleRDto,
  ProductionBatchCostRDto,
  ProductionBatchRDto,
  ProductionContextRDto,
  ProductionIndicatorsRDto,
  ProductionOperatorRDto,
} from './production-models';
import { allPages } from '../../../shared/data-access/all-pages';

const BY_NAME = { sortBy: 'name', sortDirection: 'ASC' } as const;

/** Résultat d'une création : `lot` est absent si la saisie attend le réseau (file hors ligne). */
export interface CreatedLot {
  readonly queued: boolean;
  readonly lot?: LotRDto;
}

/**
 * Production (PRD-01 à PRD-05). Lectures par `HttpClient` : produits finis et entrants (ART-04), stock de
 * l'entrepôt (STK-01), vendeuses, lots page par page, indicateurs du mois (PRD-04) et coût de revient d'un lot
 * (PRD-05).
 * Écritures par la file hors ligne (SYS-07) : « Enregistrer » crée un lot planifié sans mouvement de stock ;
 * « Valider » crée et valide le lot en une seule requête, le serveur sortant les entrants et entrant le produit
 * fini dans la même transaction (PRD-02).
 */
@Injectable({ providedIn: 'root' })
export class ProductionService {
  private readonly http = inject(HttpClient);
  private readonly outbox = inject(OutboxService);
  private readonly articles = inject(ArticleService);
  private readonly baseUrl = '/api/v1/production';

  context(): Observable<ProductionContextRDto> {
    return forkJoin({
      outputs: allPages(BY_NAME, (query) => this.articles.listForProduction('OUTPUT', query)),
      inputs: allPages(BY_NAME, (query) => this.articles.listForProduction('INPUT', query)),
      stocks: allPages(BY_NAME, (query) =>
        this.http.get<PageResponse<StockRDto>>('/api/v1/stocks', { params: toHttpParams(query) }),
      ),
      operators: this.operators(),
      indicators: this.indicators(),
    }).pipe(
      map(({ outputs, inputs, stocks, operators, indicators }) => {
        const products = outputs.items.map(toProducible);
        const options = operators.items.map(toOperator);
        return {
          nextNumber: '',
          operators: options,
          materials: inputs.items.map((article) => toMaterial(article, stocks.items)),
          products,
          kpis: toKpis(
            indicators,
            inputs.items.map((article) => article.id),
            stocks.items,
          ),
        };
      }),
    );
  }

  /** Une page de lots, le plus récent d'abord ; les noms viennent des listes déjà lues par l'écran. */
  lots(
    query: PageQuery,
    products: readonly ProducibleArticleRDto[],
    operators: readonly OperatorOption[],
  ): Observable<PageResponse<LotRDto>> {
    return this.batches(query).pipe(
      map((page) => ({
        ...page,
        items: page.items.map((batch) => toLot(batch, products, operators)),
      })),
    );
  }

  private batches(query: PageQuery): Observable<PageResponse<ProductionBatchRDto>> {
    return this.http.get<PageResponse<ProductionBatchRDto>>(`${this.baseUrl}/batches`, {
      params: toHttpParams(query),
    });
  }

  /** Indicateurs du mois en cours (PRD-04), calculés par le serveur. */
  indicators(): Observable<ProductionIndicatorsRDto> {
    return this.http.get<ProductionIndicatorsRDto>(`${this.baseUrl}/indicators`);
  }

  getById(id: string): Observable<ProductionBatchRDto> {
    return this.http.get<ProductionBatchRDto>(`${this.baseUrl}/batches/${id}`);
  }

  /** Détail et coût de revient d'un lot (PRD-05), calculés par le serveur à partir des entrants. */
  cost(id: string): Observable<LotCostRDto> {
    return this.http
      .get<ProductionBatchCostRDto>(`${this.baseUrl}/batches/${id}/cost`)
      .pipe(map(toLotCost));
  }

  operators(): Observable<PageResponse<ProductionOperatorRDto>> {
    return allPages({}, (query) =>
      this.http.get<PageResponse<ProductionOperatorRDto>>(`${this.baseUrl}/operators`, {
        params: toHttpParams(query),
      }),
    );
  }

  /**
   * `lot.validate` : création et validation en une seule requête (`production.complete`), donc rejouable
   * telle quelle hors ligne. `articleName` et `operator` servent à afficher le lot créé sans relire la liste.
   */
  createLot(
    lot: LotWDto,
    labels: Pick<LotRDto, 'articleName' | 'operator'>,
  ): Observable<CreatedLot> {
    const url = lot.validate ? `${this.baseUrl}/completed-batches` : `${this.baseUrl}/batches`;
    return this.outbox
      .submit<ProductionBatchRDto>('POST', url, toBatchWDto(lot))
      .pipe(map((result) => toCreatedLot(result, labels)));
  }

  /** Démarre un lot planifié (PRD-03) : statut « en cours », le stock ne bouge pas. */
  startLot(id: string): Observable<SubmitResult<ProductionBatchRDto>> {
    return this.outbox.submit<ProductionBatchRDto>('POST', `${this.baseUrl}/batches/${id}/start`);
  }

  /**
   * Termine (valide) un lot planifié ou en cours (PRD-02, PRD-03) : mouvements de stock et coûts figés côté
   * serveur.
   */
  completeLot(id: string): Observable<SubmitResult<ProductionBatchRDto>> {
    return this.outbox.submit<ProductionBatchRDto>(
      'POST',
      `${this.baseUrl}/batches/${id}/completion`,
    );
  }

  /** Annule un lot terminé par erreur (`production.cancel`, STK-07) : le stock revient comme avant le lot. */
  cancelLot(id: string, reason: string): Observable<SubmitResult<ProductionBatchRDto>> {
    return this.outbox.submit<ProductionBatchRDto>(
      'POST',
      `${this.baseUrl}/batches/${id}/cancellation`,
      { reason },
    );
  }
}

function toCreatedLot(
  result: SubmitResult<ProductionBatchRDto>,
  labels: Pick<LotRDto, 'articleName' | 'operator'>,
): CreatedLot {
  if (!result.body) {
    return { queued: true };
  }
  const lot = toLot(result.body, [], []);
  return { queued: result.queued, lot: { ...lot, ...labels } };
}
