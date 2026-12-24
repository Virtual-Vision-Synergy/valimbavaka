import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { PageQuery, PageResponse } from '../models/page-response';

/** Taille de page maximale du serveur. */
export const MAX_PAGE_SIZE = 100;

/**
 * Lit toute une liste paginée (SYS-15) : la première page, puis les suivantes en parallèle. À réserver aux listes
 * dont l'écran a besoin en entier (choix d'un article, totaux calculés à l'écran) ; sinon, paginer.
 */
export function allPages<T, Q extends Omit<PageQuery, 'page' | 'size'>>(
  query: Q,
  load: (query: Q & Pick<PageQuery, 'page' | 'size'>) => Observable<PageResponse<T>>,
): Observable<PageResponse<T>> {
  const at = (page: number): Observable<PageResponse<T>> =>
    load({ ...query, page, size: MAX_PAGE_SIZE });
  return at(1).pipe(
    switchMap((first) => {
      if (!(first.totalPages > 1)) {
        return of(first);
      }
      const next = Array.from({ length: first.totalPages - 1 }, (_, index) => at(index + 2));
      return forkJoin(next).pipe(
        map((pages) => ({
          ...first,
          items: [...first.items, ...pages.flatMap((page) => page.items)],
        })),
      );
    }),
  );
}
