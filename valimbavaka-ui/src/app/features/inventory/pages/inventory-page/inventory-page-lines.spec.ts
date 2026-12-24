import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { InventorySheet, InventorySheetLine } from '../../data-access/inventory-models';
import { InventoryService } from '../../data-access/inventory-service';
import { InventoryPage } from './inventory-page';

const line = (index: number): InventorySheetLine => ({
  lineId: `line-${index}`,
  articleId: `article-${index}`,
  reference: `ART-${1000 + index}`,
  barcode: `32100000${100 + index}`,
  name: `Savon ${index}`,
  theoretical: 12,
  unitCost: null,
  counted: null,
  reason: null,
});
const SHEET: InventorySheet = {
  id: 's1',
  number: 'INV-0012',
  locationLabel: 'Boutique',
  openedAt: '2026-12-23T09:30',
  openedBy: 'Hanta Rakoto',
  status: 'IN_PROGRESS',
  lines: Array.from({ length: 60 }, (_, index) => line(index)),
};

/** SYS-15 : une longue feuille de comptage s'affiche page par page, les totaux portant sur toutes les lignes. */
describe('InventoryPage · longue feuille', () => {
  let fixture: ComponentFixture<InventoryPage>;
  let element: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    const current = () => of({ session: SHEET, inProgress: [], previous: [] });
    await TestBed.configureTestingModule({
      imports: [InventoryPage],
      providers: [
        provideHttpClient(),
        provideRouter([]),
        provideTestTranslations(),
        { provide: InventoryService, useValue: { current } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(InventoryPage);
    element = fixture.nativeElement as HTMLElement;
    document.body.append(element);
    await fixture.whenStable();
  });

  afterEach(() => element.remove());

  it('montre 50 lignes et compte les 60 dans les filtres', () => {
    expect(element.querySelectorAll('input.qty')).toHaveLength(50);
    expect(element.querySelector('.range')?.textContent).toContain('1–50 sur 60');
    expect(element.querySelector('vvs-filter-chips')?.textContent).toContain('60');
  });

  it('ouvre la page de l’article scanné et place le curseur sur sa quantité', async () => {
    const scan = element.querySelector('.scan-input') as HTMLInputElement;
    scan.value = '32100000155';
    scan.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
    await fixture.whenStable();

    expect(element.querySelector('.range')?.textContent).toContain('51–60 sur 60');
    expect(document.activeElement?.id).toBe('count-article-55');
  });
});
