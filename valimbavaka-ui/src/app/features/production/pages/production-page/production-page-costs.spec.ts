import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { PRODUCTION_FIXTURE } from '../../data-access/production-fixtures';
import { ProductionService } from '../../data-access/production-service';
import { ProductionPage } from './production-page';

/** Un coût de matière absent s'affiche « Inconnu », jamais 0 Ar, et la marge n'est pas annoncée. */
describe('ProductionPage — coûts du lot saisi', () => {
  let fixture: ComponentFixture<ProductionPage>;

  const open = async (unitCost: number | null): Promise<HTMLElement> => {
    const [first, ...others] = PRODUCTION_FIXTURE.materials;
    const context = { ...PRODUCTION_FIXTURE, materials: [{ ...first, unitCost }, ...others] };
    await TestBed.configureTestingModule({
      imports: [ProductionPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        {
          provide: ProductionService,
          useValue: {
            context: () => of(context),
            lots: () => of({ items: [], page: 1, pageSize: 10, totalCount: 0, totalPages: 0 }),
          },
        },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    fixture = TestBed.createComponent(ProductionPage);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const product = element.querySelector('#lot-product') as HTMLSelectElement;
    product.value = PRODUCTION_FIXTURE.products[0].articleId;
    product.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    return element;
  };

  const costs = (element: HTMLElement): string[] =>
    Array.from(element.querySelectorAll('.costs dd')).map((item) => item.textContent?.trim() ?? '');

  it('affiche « Inconnu » pour la matière, le coût du lot et la marge', async () => {
    const element = await open(null);

    const [materials, perUnit, price, margin] = costs(element);
    expect([materials, perUnit, margin]).toEqual(['Inconnu', 'Inconnu', 'Inconnu']);
    expect(price).toContain('Ar');
    expect(element.querySelector('.mats tbody tr')?.textContent).toContain('Inconnu');
  });

  it('affiche les montants quand toutes les matières ont un coût', async () => {
    const element = await open(12000);

    expect(costs(element).join(' ')).not.toContain('Inconnu');
    expect(costs(element)[3]).toContain('%');
  });
});
