import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { PageQuery, PageResponse } from '../../../../shared/models/page-response';
import { ArticleService } from '../../../article/data-access/article-service';
import { StockMovementRDto } from '../../../stocks/data-access/stock-models';
import { buildOverview } from '../../data-access/article-sheet-testing';
import { ArticleMovements } from './article-movements';

const LOCATIONS = [
  { id: 'loc-store', label: 'Boutique', quantity: 2 },
  { id: 'loc-warehouse', label: 'Entrepôt', quantity: 10 },
];

/** SYS-15 : le journal d'un article ne s'arrête plus aux 10 derniers mouvements. */
describe('ArticleMovements', () => {
  const movements = vi.fn<(id: string, query: PageQuery) => Observable<unknown>>();
  let fixture: ComponentFixture<ArticleMovements>;
  let element: HTMLElement;

  const pageOf = (
    items: readonly StockMovementRDto[],
    totalCount: number,
  ): PageResponse<StockMovementRDto> => ({
    items: [...items],
    page: 1,
    pageSize: 10,
    totalCount,
    totalPages: Math.ceil(totalCount / 10),
  });

  const open = async (): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [ArticleMovements],
      providers: [provideTestTranslations(), { provide: ArticleService, useValue: { movements } }],
    }).compileComponents();
    fixture = TestBed.createComponent(ArticleMovements);
    fixture.componentRef.setInput('articleId', 'art-1');
    fixture.componentRef.setInput('locations', LOCATIONS);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  };

  beforeEach(() => {
    localStorage.clear();
    movements.mockReset().mockReturnValue(of(pageOf(buildOverview().recentMovements, 34)));
  });

  it('nomme l’emplacement de chaque mouvement et compte tous les mouvements', async () => {
    await open();
    const rows = Array.from(element.querySelectorAll('.rows li')).map((row) =>
      row.textContent?.replace(/\s+/g, ' ').trim(),
    );

    expect(rows[0]).toContain('Transfert · Boutique');
    expect(rows[1]).toContain('Transfert · Entrepôt');
    expect(element.querySelector('.range')?.textContent).toContain('1–10 sur 34');
  });

  it('lit la page suivante, puis repart de la première pour un autre article', async () => {
    await open();

    element.querySelector<HTMLButtonElement>('[aria-label="Page suivante"]')?.click();
    await fixture.whenStable();
    expect(movements).toHaveBeenLastCalledWith('art-1', { page: 2, size: 10 });

    fixture.componentRef.setInput('articleId', 'art-2');
    await fixture.whenStable();
    expect(movements).toHaveBeenLastCalledWith('art-2', { page: 1, size: 10 });
  });

  it('dit qu’il n’y a aucun mouvement, sans pagination', async () => {
    movements.mockReturnValue(of(pageOf([], 0)));
    await open();

    expect(element.textContent).toContain('Aucun mouvement de stock pour cet article.');
    expect(element.querySelector('vvs-pagination')).toBeNull();
  });

  it('propose de réessayer quand la lecture échoue', async () => {
    movements.mockReturnValue(throwError(() => new Error('réseau')));
    await open();

    expect(element.querySelector('vvs-list-state')).not.toBeNull();
  });
});
