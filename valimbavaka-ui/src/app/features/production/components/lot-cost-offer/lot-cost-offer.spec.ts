import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ApiError } from '../../../../core/http/problem-detail';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ArticleService } from '../../../article/data-access/article-service';
import { LotCostRDto } from '../../data-access/production-models';
import { LotCostOffer, offeredCost } from './lot-cost-offer';

const lot = (overrides: Partial<LotCostRDto> = {}): LotCostRDto => ({
  id: 'b1',
  number: 'LOT-00003',
  articleId: 'soap',
  articleName: 'Savon coco',
  quantity: 30,
  status: 'VALIDATED',
  completedOn: '2026-12-28',
  estimated: false,
  lines: [],
  materialCost: 150010,
  unitCost: 5000.33,
  uncosted: 0,
  salePrice: 10000,
  margin: 50,
  articleCost: 4000,
  latest: true,
  ...overrides,
});

/** PRD-06 : le coût d'un lot n'est reporté sur la fiche qu'après l'accord de l'administrateur. */
describe('LotCostOffer', () => {
  const changeCost = vi.fn();
  const done = vi.fn();
  let fixture: ComponentFixture<LotCostOffer>;
  let element: HTMLElement;

  const open = async (value: LotCostRDto): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [LotCostOffer],
      providers: [provideTestTranslations(), { provide: ArticleService, useValue: { changeCost } }],
    }).compileComponents();
    fixture = TestBed.createComponent(LotCostOffer);
    fixture.componentRef.setInput('lot', value);
    fixture.componentInstance.done.subscribe(done);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  const apply = async (): Promise<void> => {
    element.querySelector<HTMLButtonElement>('button')?.click();
    await fixture.whenStable();
  };

  const lastToast = (): string | undefined =>
    TestBed.inject(ToastService).toasts().at(-1)?.messageKey;

  beforeEach(() => {
    changeCost.mockReset().mockReturnValue(of({ queued: false, body: {} }));
    done.mockReset();
  });

  it('propose le coût du lot en ariary entiers, aussi quand la fiche n’a pas de coût', () => {
    expect(offeredCost(lot())).toBe(5000);
    expect(offeredCost(lot({ articleCost: null }))).toBe(5000);
  });

  it.each([
    ['même coût, à l’arrondi près', { articleCost: 5000 }],
    ['lot suivi d’un plus récent', { latest: false }],
    ['lot non terminé', { status: 'CURING' }],
    ['lot annulé', { status: 'CANCELLED', latest: false }],
    ['entrant sans coût', { unitCost: null }],
  ] as const)('ne propose rien : %s', async (_case, overrides) => {
    await open(lot(overrides));

    expect(offeredCost(lot(overrides))).toBeNull();
    expect(element.querySelector('button')).toBeNull();
  });

  it('montre les deux coûts, puis met à jour la fiche', async () => {
    await open(lot());
    const amounts = Array.from(element.querySelectorAll('dd')).map((dd) =>
      dd.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(amounts).toEqual(['4 000 Ar', '5 000 Ar']);
    expect(changeCost).not.toHaveBeenCalled();

    await apply();

    expect(changeCost).toHaveBeenCalledWith('soap', 5000);
    expect(lastToast()).toBe('production.costOffer.saved');
    expect(done).toHaveBeenCalledTimes(1);
  });

  it('hors ligne, dit que la saisie attend le réseau', async () => {
    changeCost.mockReturnValue(of({ queued: true }));
    await open(lot());

    await apply();

    expect(lastToast()).toBe('common.queuedSaved');
  });

  it('garde la proposition si le serveur refuse', async () => {
    changeCost.mockReturnValue(throwError(() => new ApiError(403, 'FORBIDDEN', 'Accès refusé')));
    await open(lot());

    await apply();

    expect(lastToast()).toBe('production.costOffer.failed');
    expect(done).not.toHaveBeenCalled();
    expect(element.querySelector('button')?.disabled).toBe(false);
  });
});
