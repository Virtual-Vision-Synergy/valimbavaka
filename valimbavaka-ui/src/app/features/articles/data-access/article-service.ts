import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { ArticleService as ArticleApi } from '../../article/data-access/article-service';
import { ReferentialService } from '../../referential/data-access/referential-service';
import { ArticleSheet, toArticleSheet } from './article-sheet';

/**
 * Fiche 360° d'un article (ART-06), lue par `GET /api/v1/articles/{id}/overview`. La liste, la création et la
 * modification passent par `features/article`.
 */
@Injectable({ providedIn: 'root' })
export class ArticleService {
  private readonly api = inject(ArticleApi);
  private readonly referential = inject(ReferentialService);

  /** Fiche 360° : un seul appel au serveur, plus les gammes du référentiel pour l'étiquette de gamme. */
  sheet(id: string): Observable<ArticleSheet> {
    return forkJoin({
      overview: this.api.overview(id),
      ranges: this.referential.listProductRanges(),
    }).pipe(map(({ overview, ranges }) => toArticleSheet(overview, ranges)));
  }
}
