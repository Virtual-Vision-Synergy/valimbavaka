import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { CreditNoteService } from '../../data-access/credit-note-service';
import { InvoiceService } from '../../data-access/invoice-service';
import { InvoiceRDto, SaleDetailRDto, SaleSummaryRDto } from '../../data-access/sales-models';
import { SalesService } from '../../data-access/sales-service';
import { SALES_ROUTES } from '../../sales.routes';
import { SalesPage } from './sales-page';

const SALE: SaleSummaryRDto = {
  id: 'vente-42',
  number: 'VTE-0042',
  businessDate: '2026-12-20',
  createdAt: '2026-12-20T07:52:00Z',
  salesChannelId: 'canal-boutique',
  salesChannelLabel: 'Boutique',
  sellerId: 'miora',
  sellerName: 'Miora Rakoto',
  paymentMethod: 'CASH',
  status: 'VALIDATED',
  subtotal: 17000,
  discountAmount: 0,
  total: 17000,
  lines: [{ articleId: 'savon', articleName: 'Savon coco', quantity: 2, lineTotal: 17000 }],
};

const DETAIL: SaleDetailRDto = {
  ...SALE,
  promotion: null,
  invoice: null,
  commission: null,
  lines: [
    {
      articleId: 'savon',
      articleCode: 'ART-0001',
      articleName: 'Savon coco',
      quantity: 2,
      unitPrice: 8500,
      lineTotal: 17000,
    },
  ],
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
  sellerId: 'miora',
  sellerName: 'Miora Rakoto',
  paymentMethod: 'CASH',
  issuerName: 'By Valimbavaka Cosmetics',
  issuerNif: null,
  subtotal: 17000,
  discountAmount: 0,
  total: 17000,
  lines: [
    { articleId: 'savon', label: 'Savon coco', quantity: 2, unitPrice: 8500, lineTotal: 17000 },
  ],
};

/** Ventes du jour (VTE-07) : tableau en pleine largeur, puis détail et facture de la vente choisie. */
describe('SalesPage', () => {
  let fixture: ComponentFixture<SalesPage>;
  let element: HTMLElement;

  async function render(...sales: SaleSummaryRDto[]): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [SalesPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: ReferentialService, useValue: { listSalesChannels: () => of([]) } },
        { provide: InvoiceService, useValue: { getBySale: vi.fn(() => of(INVOICE)) } },
        { provide: CreditNoteService, useValue: { getByInvoice: vi.fn(), issue: vi.fn() } },
        {
          provide: SalesService,
          useValue: {
            list: () =>
              of({ items: sales, page: 1, pageSize: 10, totalCount: sales.length, totalPages: 1 }),
            detail: () => of(DETAIL),
          },
        },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    fixture = TestBed.createComponent(SalesPage);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  const cell = (): string => element.querySelector('td.c-sale')?.textContent ?? '';

  it("donne toute la largeur au tableau tant qu'aucune vente n'est choisie", async () => {
    await render(SALE);

    expect(element.querySelector('.sales-grid')?.classList).not.toContain('with-side');
    expect(element.querySelector('vvs-invoice-panel')).toBeNull();
    expect(element.querySelector('button.row-link')?.textContent?.trim()).toBe('Voir');
  });

  it('ouvre le détail et la facture à côté du tableau, « Voir » restant affiché', async () => {
    await render(SALE);

    element.querySelector<HTMLButtonElement>('button.row-link')?.click();
    await fixture.whenStable();

    expect(element.querySelector('.sales-grid')?.classList).toContain('with-side');
    expect(element.querySelector('vvs-sale-detail-panel')).not.toBeNull();
    expect(element.querySelector('vvs-invoice-panel')).not.toBeNull();
    expect(element.querySelector('button.row-link')?.getAttribute('aria-pressed')).toBe('true');
  });

  it("distingue « Avoir émis » (vente d'une journée clôturée) de « Annulée »", async () => {
    await render({ ...SALE, status: 'REVERSED' });
    expect(cell()).toContain('Avoir émis');
    expect(cell()).not.toContain('Annulée');
  });

  it('garde « Annulée » pour une vente annulée le jour même', async () => {
    await render({ ...SALE, status: 'CANCELLED' });
    expect(cell()).toContain('Annulée');
    expect(cell()).not.toContain('Avoir émis');
  });

  it("n'annonce plus l'écran « en construction »", () => {
    expect(SALES_ROUTES.every((route) => route.data?.['underConstruction'] !== true)).toBe(true);
  });
});
