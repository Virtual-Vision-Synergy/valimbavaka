import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ArticleService } from '../../../article/data-access/article-service';
import { SupplierReceiptRDto } from '../../data-access/stock-models';
import { ArticleCostOffer, costChanges } from './article-cost-offer';

const RECEIPT = {
  lines: [
    { articleId: 'soap', articleName: 'Savon', quantity: 10, unitCost: 3200, articleCost: 3000 },
    { articleId: 'oil', articleName: 'Huile', quantity: 2, unitCost: 8000, articleCost: null },
    { articleId: 'clay', articleName: 'Argile', quantity: 4, unitCost: 500, articleCost: 500 },
    { articleId: 'box', articleName: 'Boîte', quantity: 0, unitCost: 900, articleCost: 800 },
  ],
} as unknown as SupplierReceiptRDto;

/** STK-07 : le coût reçu n'est reporté sur la fiche qu'après l'accord de l'administrateur. */
describe('ArticleCostOffer', () => {
  const changeCost = vi.fn();
  const done = vi.fn();
  let fixture: ComponentFixture<ArticleCostOffer>;
  let element: HTMLElement;

  beforeEach(async () => {
    changeCost.mockReset().mockReturnValue(of({ queued: false, body: {} }));
    done.mockReset();
    await TestBed.configureTestingModule({
      imports: [ArticleCostOffer],
      providers: [provideTestTranslations(), { provide: ArticleService, useValue: { changeCost } }],
    }).compileComponents();
    fixture = TestBed.createComponent(ArticleCostOffer);
    fixture.componentRef.setInput('receipt', RECEIPT);
    fixture.componentInstance.done.subscribe(done);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('ne retient que les lignes reçues dont le coût diffère de la fiche', () => {
    expect(costChanges(RECEIPT).map((line) => line.articleId)).toEqual(['soap', 'oil']);
    expect(element.querySelectorAll('li')).toHaveLength(2);
    expect(element.textContent).toContain('Sans coût');
  });

  it('met à jour seulement les articles laissés cochés', async () => {
    element.querySelectorAll<HTMLInputElement>('input')[1].click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.btn-primary')?.click();
    await fixture.whenStable();

    expect(changeCost).toHaveBeenCalledTimes(1);
    expect(changeCost).toHaveBeenCalledWith('soap', 3200);
    expect(done).toHaveBeenCalled();
  });

  it('ne change aucune fiche si l’administrateur les garde', () => {
    element.querySelector<HTMLButtonElement>('.btn-secondary')?.click();

    expect(changeCost).not.toHaveBeenCalled();
    expect(done).toHaveBeenCalled();
  });
});
