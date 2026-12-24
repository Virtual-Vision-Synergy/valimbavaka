import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';
import { KnownArticle } from './entry-description';

/** Lecture des noms d'articles, pour dire ce que contient une vente saisie sans ses libellés (SYS-17). */
@Injectable({ providedIn: 'root' })
export class SyncService {
  private readonly http = inject(HttpClient);

  /** Articles vendables ; liste vide sans réseau ou sans le droit de vendre : la page compte alors les unités. */
  sellableArticles(): Observable<readonly KnownArticle[]> {
    return this.http.get<{ articles: readonly KnownArticle[] }>('/api/v1/sales/form').pipe(
      map((form) => form.articles),
      catchError(() => of([])),
    );
  }
}
