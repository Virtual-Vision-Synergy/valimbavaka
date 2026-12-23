import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { InvoiceService } from '../../../sales/data-access/invoice-service';
import { InvoiceRDto } from '../../../sales/data-access/sales-models';
import { SaleRDto } from '../../data-access/pos-models';
import { PosLastSale } from './pos-last-sale';

const SALE: SaleRDto = {
  id: 'sale-42',
  number: 'VTE-0042',
  businessDayId: 'day-1',
  businessDate: '2026-12-22',
  salesChannelId: 'channel-store',
  stockLocationId: 'location-store',
  sellerId: 'seller-miora',
  paymentMethod: 'CASH',
  payments: [{ paymentMethod: 'CASH', amount: 8500 }],
  status: 'VALIDATED',
  subtotal: 8500,
  discountAmount: 0,
  promotionId: null,
  total: 8500,
  lines: [
    { articleId: 'savon', quantity: 1, offeredQuantity: 0, unitPrice: 8500, lineTotal: 8500 },
  ],
  createdAt: '2026-12-22T08:35:00Z',
  createdBy: 'seller-miora',
};

const INVOICE: InvoiceRDto = {
  id: 'facture-1',
  number: 'FAC-2026-0042',
  saleId: SALE.id,
  saleNumber: SALE.number,
  issuedAt: SALE.createdAt,
  businessDate: SALE.businessDate,
  status: 'VALIDATED',
  salesChannelLabel: 'Boutique',
  sellerId: SALE.sellerId,
  sellerName: 'Miora Rakoto',
  paymentMethod: 'CASH',
  payments: [{ paymentMethod: 'CASH', amount: 8500 }],
  issuerName: 'By Valimbavaka Cosmetics',
  issuerNif: null,
  subtotal: 8500,
  discountAmount: 0,
  total: 8500,
  lines: [
    { articleId: 'savon', label: 'Savon noir', quantity: 1, unitPrice: 8500, lineTotal: 8500 },
  ],
};

/** Vente qui vient d'être encaissée (VTE-02) : ouvrir la vente, imprimer le reçu du client. */
describe('PosLastSale', () => {
  let fixture: ComponentFixture<PosLastSale>;
  let element: HTMLElement;
  const getBySale = vi.fn<(saleId: string) => Observable<InvoiceRDto>>();
  const show = vi.fn();
  const print = vi.fn();

  async function render(role: 'ADMIN' | 'SELLER', userId: string): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [PosLastSale],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: InvoiceService, useValue: { getBySale } },
        { provide: ToastService, useValue: { show, toasts: () => [] } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', { ...buildUser(role), id: userId });
    fixture = TestBed.createComponent(PosLastSale);
    fixture.componentRef.setInput('sale', SALE);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  const printButton = () => element.querySelector<HTMLButtonElement>('button.btn-primary');
  const openLink = () => element.querySelector<HTMLAnchorElement>('a.btn');

  beforeEach(() => {
    getBySale.mockReset().mockReturnValue(of(INVOICE));
    show.mockReset();
    print.mockReset();
    vi.spyOn(window, 'print').mockImplementation(print);
  });

  afterEach(() => vi.restoreAllMocks());

  it('propose « Ouvrir la vente » vers la vente enregistrée et « Imprimer »', async () => {
    await render('SELLER', 'seller-miora');

    expect(element.querySelector('.title')?.textContent).toContain('VTE-0042');
    expect(openLink()?.textContent).toContain('Ouvrir la vente');
    expect(openLink()?.getAttribute('href')).toBe('/sales?sale=VTE-0042');
    expect(printButton()?.textContent).toContain('Imprimer');
  });

  it('imprime en un geste la facture émise de la vente', async () => {
    await render('SELLER', 'seller-miora');

    printButton()?.click();

    expect(getBySale).toHaveBeenCalledWith('sale-42');
    expect(element.querySelector('.print-area')?.textContent).toContain('FAC-2026-0042');
    expect(print).toHaveBeenCalledTimes(1);
  });

  it("n'imprime rien quand le reçu n'a pas pu être chargé, puis réussit au second essai", async () => {
    getBySale.mockReturnValueOnce(throwError(() => new Error('réseau')));
    await render('SELLER', 'seller-miora');

    printButton()?.click();
    await fixture.whenStable();
    expect(print).not.toHaveBeenCalled();
    expect(show).toHaveBeenCalledWith('pos.lastSale.printFailed', {}, 'danger');

    printButton()?.click();
    expect(print).toHaveBeenCalledTimes(1);
  });

  it('laisse aussi ouvrir la vente saisie pour une collègue', async () => {
    await render('SELLER', 'seller-lova');

    expect(openLink()).not.toBeNull();
    expect(printButton()?.disabled).toBe(false);
  });
});
