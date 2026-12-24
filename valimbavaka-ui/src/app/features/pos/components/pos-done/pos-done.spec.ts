import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NEVER } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { InvoiceService } from '../../../sales/data-access/invoice-service';
import { FinishedSale } from '../../data-access/finished-sale';
import { SaleRDto } from '../../data-access/pos-models';
import { PosDone } from './pos-done';

const SALE = { id: 'sale-42', number: 'VTE-0042', total: 8500 } as SaleRDto;
const PAID: FinishedSale = { sale: SALE, total: 8500, displayedTotal: 8500, change: 1500 };

/** Fin de la vente (VTE-11) : la monnaie d'abord, puis le reçu et la vente suivante. */
describe('PosDone', () => {
  let fixture: ComponentFixture<PosDone>;
  const root = (): HTMLElement => fixture.nativeElement as HTMLElement;

  const show = async (finished: FinishedSale, role: 'ADMIN' | 'SELLER' = 'SELLER') => {
    await TestBed.configureTestingModule({
      imports: [PosDone],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: InvoiceService, useValue: { getBySale: () => NEVER } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(PosDone);
    fixture.componentRef.setInput('finished', finished);
    // Pas de whenStable : la facture ne répond jamais ici, l'attente ne finirait pas.
    fixture.detectChanges();
  };

  it('montre la monnaie à rendre et le reçu de la vente', async () => {
    await show(PAID);

    expect(root().querySelector('.change strong')?.textContent).toContain(formatAriary(1500));
    expect(root().querySelector('.last-sale')?.textContent).toContain('VTE-0042');
  });

  it('dit que le compte est bon, et rien du tout sans espèces', async () => {
    await show({ ...PAID, change: 0 });
    expect(root().querySelector('.change')?.textContent).toContain('rien à rendre');

    fixture.componentRef.setInput('finished', { ...PAID, change: null });
    fixture.detectChanges();
    expect(root().querySelector('.change')).toBeNull();
  });

  it('avertit quand le prix a changé et dit ce qui manque', async () => {
    await show({ ...PAID, total: 11000, change: -1000 });

    expect(root().querySelector('.warning')?.textContent).toContain(formatAriary(11000));
    expect(root().querySelector('.change.missing')?.textContent).toContain(formatAriary(1000));
  });

  it('hors connexion, ne propose pas de reçu et dit quand il viendra', async () => {
    await show({ ...PAID, sale: null });

    expect(root().querySelector('.last-sale')).toBeNull();
    expect(root().textContent).toContain('partira toute seule');
  });

  it('dit à chacun quoi faire en cas d’erreur', async () => {
    await show(PAID, 'ADMIN');
    expect(root().textContent).toContain('Émettre un avoir');

    TestBed.resetTestingModule();
    await show(PAID, 'SELLER');
    expect(root().textContent).toContain('prévenez l');
  });
});
