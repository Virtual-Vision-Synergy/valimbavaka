import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { StockAlertRDto } from '../../data-access/stock-models';
import { ThresholdAlerts } from './threshold-alerts';

const alert = (overrides: Partial<StockAlertRDto>): StockAlertRDto => ({
  articleId: 'art-1',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  unit: 'PIECE',
  quantity: 12.5,
  threshold: 40,
  shortage: 27.5,
  suggestedQuantity: 30,
  supplierId: 'sup-1',
  supplierName: 'Huiles Ravo',
  leadTimeDays: 7,
  expectedDeliveryDate: '2026-11-10',
  ...overrides,
});

/** STK-04 : liste des articles sous le seuil, telle que calculée par le serveur ; FRS-04 : délai fournisseur. */
describe('ThresholdAlerts', () => {
  let fixture: ComponentFixture<ThresholdAlerts>;
  let element: HTMLElement;

  const render = async (alerts: StockAlertRDto[]): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [ThresholdAlerts],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(ThresholdAlerts);
    fixture.componentRef.setInput('alerts', alerts);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    element = fixture.nativeElement as HTMLElement;
  };

  /** Texte de chaque ligne, cellules séparées par « | » (Angular retire les espaces entre balises). */
  const rows = (): string[] =>
    Array.from(element.querySelectorAll('tbody tr')).map((row) =>
      Array.from(row.querySelectorAll('td'))
        .map((cell) => cell.textContent?.trim() ?? '')
        .join(' | '),
    );

  it('affiche stock actuel, seuil, manque et quantité suggérée avec son unité', async () => {
    await render([alert({})]);

    const headers = Array.from(element.querySelectorAll('thead th')).map((th) =>
      th.textContent?.trim(),
    );
    expect(headers).toEqual([
      'Article',
      'Stock actuel',
      'Seuil',
      'Manque',
      'Quantité suggérée',
      'Fournisseur · délai',
    ]);
    expect(rows()[0]).toContain('12,5 | 40 | 27,5 | 30');
    expect(element.querySelector('tbody .unit')?.textContent?.trim()).toBe('Pièce');
    expect(rows()[0]).toContain('Sous le seuil');
  });

  it('affiche le fournisseur, son délai et la date de livraison prévue', async () => {
    await render([
      alert({
        supplierName: 'Provence Essences',
        leadTimeDays: 30,
        expectedDeliveryDate: '2026-12-03',
      }),
    ]);

    const supplier = element.querySelector('tbody td.supplier');
    expect(supplier?.querySelector('.cell-title')?.textContent?.trim()).toBe('Provence Essences');
    expect(supplier?.querySelector('.cell-sub')?.textContent?.trim()).toBe(
      '30 j · livraison prévue le 03/12/2026',
    );
  });

  it('indique la fabrication interne pour un article sans fournisseur', async () => {
    await render([
      alert({
        supplierId: null,
        supplierName: null,
        leadTimeDays: null,
        expectedDeliveryDate: null,
      }),
    ]);

    expect(element.querySelector('tbody td.supplier')?.textContent?.trim()).toBe(
      'Fabrication interne (atelier)',
    );
  });

  it('signale une rupture quand le stock est nul', async () => {
    await render([alert({ quantity: 0, threshold: 15, shortage: 15, suggestedQuantity: 20 })]);

    expect(rows()[0]).toContain('En rupture');
    expect(rows()[0]).toContain('0 | 15 | 15 | 20');
  });

  it('garde l’ordre du serveur et découpe la liste, le titre comptant toutes les alertes (SYS-15)', async () => {
    await render(
      Array.from({ length: 12 }, (_, index) =>
        alert({ articleId: `a-${index}`, code: `ART-00${30 - index}` }),
      ),
    );
    expect(rows()).toHaveLength(10);
    expect(rows()[0]).toContain('ART-0030');
    expect(element.querySelector('h2')?.textContent).toContain('12 articles');

    element.querySelector<HTMLButtonElement>('button[aria-label="Page suivante"]')?.click();
    await fixture.whenStable();

    expect(rows().map((row) => row.match(/ART-\d+/)?.[0])).toEqual(['ART-0020', 'ART-0019']);
  });
});
