import { TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { DeliveryArticles } from './delivery-articles';

describe('DeliveryArticles', () => {
  it('nomme chaque article avec sa quantité', async () => {
    await TestBed.configureTestingModule({
      imports: [DeliveryArticles],
      providers: [provideTestTranslations()],
    }).compileComponents();
    const fixture = TestBed.createComponent(DeliveryArticles);
    fixture.componentRef.setInput('articles', [
      { id: 'soap', name: 'Savon noir', quantity: 2 },
      { id: 'oil', name: 'Huile de coco', quantity: 1.5 },
    ]);
    await fixture.whenStable();

    const items = [...(fixture.nativeElement as HTMLElement).querySelectorAll('li')].map((item) =>
      item.textContent.replace(/\s+/g, ' ').trim(),
    );
    expect(items).toEqual(['2 × Savon noir', '1,5 × Huile de coco']);
  });
});
