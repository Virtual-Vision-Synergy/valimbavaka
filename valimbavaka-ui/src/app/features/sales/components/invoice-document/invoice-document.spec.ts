import { TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SalePaymentRDto } from '../../../../shared/models/commerce';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { InvoiceView } from '../../data-access/sales-models';
import { InvoiceDocument } from './invoice-document';

const INVOICE: InvoiceView = {
  number: 'FAC-2026-0042',
  issuedAt: '22/12/2026 10:52',
  status: 'PAID',
  saleNumber: 'VTE-0042',
  channelLabel: 'Boutique',
  sellerName: 'Miora Rakoto',
  payments: [{ paymentMethod: 'CASH', amount: 80000 }],
  issuerName: 'By Valimbavaka Cosmetics',
  issuerNif: null,
  lines: [],
  subtotal: 80000,
  discountLabel: null,
  discount: 0,
  total: 80000,
};

/** Règlement imprimé sur la facture et le reçu (VTE-05). */
describe('InvoiceDocument', () => {
  const render = async (payments: readonly SalePaymentRDto[]): Promise<HTMLElement> => {
    await TestBed.configureTestingModule({
      imports: [InvoiceDocument],
      providers: [provideTestTranslations()],
    }).compileComponents();
    const fixture = TestBed.createComponent(InvoiceDocument);
    fixture.componentRef.setInput('invoice', { ...INVOICE, payments });
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  };

  it('imprime le montant réglé avec chaque mode quand le paiement est partagé', async () => {
    const element = await render([
      { paymentMethod: 'CASH', amount: 50000 },
      { paymentMethod: 'MVOLA', amount: 30000 },
    ]);

    const paid = Array.from(element.querySelectorAll('.paid')).map((row) => [
      row.querySelector('dt')?.textContent?.trim(),
      row.querySelector('dd')?.textContent?.trim(),
    ]);
    expect(paid).toEqual([
      ['Réglé en Espèces', formatAriary(50000)],
      ['Réglé en MVola', formatAriary(30000)],
    ]);
  });

  it("n'ajoute aucune ligne avec un seul mode, nommé dans l'en-tête", async () => {
    const element = await render(INVOICE.payments);

    expect(element.querySelector('.paid')).toBeNull();
    expect(element.querySelector('.parties')?.textContent).toContain('Espèces');
  });
});
