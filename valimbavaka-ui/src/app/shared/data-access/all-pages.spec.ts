import { firstValueFrom, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { PageQuery, PageResponse } from '../models/page-response';
import { allPages } from './all-pages';

const pageOf = (page: number, totalPages: number): PageResponse<string> => ({
  items: [`p${page}`],
  page,
  pageSize: 100,
  totalCount: totalPages,
  totalPages,
});

describe('allPages', () => {
  it('ne fait qu’une requête quand tout tient sur une page', async () => {
    const load = vi.fn((query: PageQuery) => of(pageOf(query.page, 1)));

    const result = await firstValueFrom(allPages({ sortBy: 'name' }, load));

    expect(result.items).toEqual(['p1']);
    expect(load.mock.calls).toEqual([[{ sortBy: 'name', page: 1, size: 100 }]]);
  });

  it('lit les pages suivantes et les remet dans l’ordre', async () => {
    const load = vi.fn((query: PageQuery) => of(pageOf(query.page, 3)));

    const result = await firstValueFrom(allPages({}, load));

    expect(result.items).toEqual(['p1', 'p2', 'p3']);
    expect(result.totalCount).toBe(3);
    expect(load).toHaveBeenCalledTimes(3);
  });

  it('renvoie une liste vide telle quelle', async () => {
    const empty = { ...pageOf(1, 0), items: [] };

    expect(await firstValueFrom(allPages({}, () => of(empty)))).toEqual(empty);
  });

  it('échoue si une page manque, plutôt que de rendre une liste incomplète', async () => {
    const load = (query: PageQuery) =>
      query.page === 2 ? throwError(() => new Error('réseau')) : of(pageOf(query.page, 2));

    await expect(firstValueFrom(allPages({}, load))).rejects.toThrow('réseau');
  });
});
