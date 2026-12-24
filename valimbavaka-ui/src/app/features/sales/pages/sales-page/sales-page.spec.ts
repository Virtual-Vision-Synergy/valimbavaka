import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ExpenseService } from '../../../expenses/data-access/expense-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { CreditNoteService } from '../../data-access/credit-note-service';
import { InvoiceService } from '../../data-access/invoice-service';
import {
  DayPaymentsRDto,
  InvoiceRDto,
  SaleDaySummaryRDto,
  SaleDetailRDto,
  SaleSummaryRDto,
} from '../../data-access/sales-models';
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
  payments: [{ paymentMethod: 'CASH', amount: 17000 }],
  status: 'VALIDATED',
  subtotal: 17000,
  discountAmount: 0,
  total: 17000,
  lines: [{ articleId: 'savon', articleName: 'Savon coco', quantity: 2, lineTotal: 17000 }],
};

const DETAIL: SaleDetailRDto = {
  ...SALE,
  specialDiscountAmount: 0,
  promotion: null,
  invoice: null,
  commission: null,
  lines: [
    {
      articleId: 'savon',
      articleCode: 'ART-0001',
      articleName: 'Savon coco',
      quantity: 2,
      offeredQuantity: 0,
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
  payments: [{ paymentMethod: 'CASH', amount: 17000 }],
  issuerName: 'By Valimbavaka Cosmetics',
  issuerNif: null,
  subtotal: 17000,
  discountAmount: 0,
  total: 17000,
  lines: [
    { articleId: 'savon', label: 'Savon coco', quantity: 2, unitPrice: 8500, lineTotal: 17000 },
  ],
};

const SUMMARY: SaleDaySummaryRDto = {
  businessDate: '2026-12-20',
  quantity: 5,
  amount: 42500,
  articles: [
    {
      articleId: 'savon',
      articleCode: 'ART-0001',
      articleName: 'Savon coco',
      quantity: 5,
      amount: 42500,
    },
  ],
  returnedQuantity: 0,
  returnedAmount: 0,
  returnedArticles: [],
  netAmount: 42500,
  sellers: [
    { id: 'miora', name: 'Miora Rakoto' },
    { id: buildUser('SELLER').id, name: 'Moi Même' },
  ],
};

/** Ventes du jour (VTE-07) : tableau en pleine largeur, puis détail et facture de la vente choisie. */
const PAYMENTS: DayPaymentsRDto = {
  businessDate: '2026-12-24',
  cashHidden: false,
  payments: [
    {
      paymentMethod: 'CASH',
      salesCount: 2,
      sold: 22000,
      refunded: 3000,
      services: 1000,
      net: 20000,
    },
    { paymentMethod: 'MVOLA', salesCount: 1, sold: 15500, refunded: 0, services: 0, net: 15500 },
  ],
};

describe('SalesPage', () => {
  let fixture: ComponentFixture<SalesPage>;
  let element: HTMLElement;
  const list = vi.fn();
  const daySummary = vi.fn();
  const dayPayments = vi.fn();
  const expenses = vi.fn();

  async function render(...sales: SaleSummaryRDto[]): Promise<void> {
    await renderAs('ADMIN', ...sales);
  }

  async function renderAs(role: 'ADMIN' | 'SELLER', ...sales: SaleSummaryRDto[]): Promise<void> {
    list
      .mockReset()
      .mockReturnValue(
        of({ items: sales, page: 1, pageSize: 10, totalCount: sales.length, totalPages: 1 }),
      );
    daySummary.mockReset().mockReturnValue(of(SUMMARY));
    dayPayments.mockReset().mockReturnValue(of(PAYMENTS));
    expenses.mockReset().mockReturnValue(of({ total: 12500 }));
    await TestBed.configureTestingModule({
      imports: [SalesPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: ReferentialService, useValue: { listSalesChannels: () => of([]) } },
        { provide: ExpenseService, useValue: { summary: expenses } },
        { provide: InvoiceService, useValue: { getBySale: vi.fn(() => of(INVOICE)) } },
        { provide: CreditNoteService, useValue: { getByInvoice: vi.fn(), issue: vi.fn() } },
        {
          provide: SalesService,
          useValue: {
            list,
            daySummary,
            dayPayments,
            detail: () => of(DETAIL),
          },
        },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(SalesPage);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  const cell = (): string => element.querySelector('td.c-sale')?.textContent ?? '';
  const net = (): string =>
    element.querySelector('.net strong')?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  it("donne toute la largeur au tableau tant qu'aucune vente n'est choisie", async () => {
    await render(SALE);

    expect(element.querySelector('.sales-grid')?.classList).not.toContain('with-side');
    expect(element.querySelector('vvs-invoice-panel')).toBeNull();
    expect(element.querySelector('button.row-link')?.textContent?.trim()).toBe('Voir');
  });

  it('retire les dépenses internes des ventes du jour, y compris pour une vendeuse', async () => {
    await renderAs('SELLER', SALE);

    const amounts = Array.from(element.querySelectorAll('.day-net dd')).map((dd) =>
      dd.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(amounts).toEqual(['42 500 Ar', '−12 500 Ar']);
    expect(net()).toBe('30 000 Ar');
  });

  it('ne retire pas les dépenses des ventes d’une seule vendeuse', async () => {
    await render(SALE);
    const field = element.querySelector('#sales-seller') as HTMLSelectElement;
    field.value = 'miora';
    field.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(element.querySelectorAll('.day-net dd')).toHaveLength(1);
    expect(net()).toBe('42 500 Ar');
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

  it('ramène à la vente quittée depuis son détail (SYS-18)', async () => {
    await render(SALE);
    element.querySelector<HTMLButtonElement>('button.row-link')?.click();
    await fixture.whenStable();

    element.querySelector<HTMLButtonElement>('.to-list')?.click();

    expect(document.activeElement).toBe(element.querySelector('button.row-link'));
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

  const sellerSelect = (): HTMLSelectElement | null =>
    element.querySelector<HTMLSelectElement>('#sales-seller');

  const chooseSeller = async (value: string): Promise<void> => {
    const select = sellerSelect();
    if (select) {
      select.value = value;
      select.dispatchEvent(new Event('change'));
    }
    await fixture.whenStable();
  };

  it('montre les articles vendus du jour, avec quantité et montant', async () => {
    await render(SALE);

    const sold = element.querySelector('vvs-sold-articles')?.textContent;
    expect(sold).toContain('Savon coco');
    expect(sold).toContain('5');
  });

  it('montre à part ce qui est revenu d’un autre jour et le retire du net (VTE-12)', async () => {
    await render(SALE);
    expect(element.querySelectorAll('vvs-sold-articles details')).toHaveLength(1);

    daySummary.mockReturnValue(
      of({
        ...SUMMARY,
        returnedQuantity: 2,
        returnedAmount: 24000,
        returnedArticles: [
          {
            articleId: 'huile',
            articleCode: 'ART-0002',
            articleName: 'Huile de coco',
            quantity: 2,
            amount: 24000,
          },
        ],
        netAmount: 18500,
      }),
    );
    await chooseSeller('ME');
    await chooseSeller('ALL');

    const blocks = Array.from(element.querySelectorAll('vvs-sold-articles details'));
    expect(blocks.map((block) => block.querySelector('h2')?.textContent)).toEqual([
      'Articles vendus',
      'Articles rendus',
    ]);
    expect(blocks[0].textContent).not.toContain('Huile de coco');
    expect(blocks[1].textContent).toContain('Huile de coco');
    const amounts = Array.from(element.querySelectorAll('.day-net dd')).map((dd) =>
      dd.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(amounts).toEqual(['42 500 Ar', '−24 000 Ar', '−12 500 Ar']);
    expect(net()).toBe('6 000 Ar');
  });

  it('laisse une vendeuse voir toutes les ventes, puis les siennes ou celles d’une collègue', async () => {
    await renderAs('SELLER', SALE);
    const me = buildUser('SELLER').id;

    expect(list).toHaveBeenLastCalledWith(expect.objectContaining({ sellerId: undefined }));
    const values = Array.from(sellerSelect()?.options ?? []).map((option) => option.value);
    expect(values).toEqual(['ALL', 'ME', 'miora']);

    await chooseSeller('ME');
    expect(list).toHaveBeenLastCalledWith(expect.objectContaining({ sellerId: me }));

    await chooseSeller('miora');
    expect(list).toHaveBeenLastCalledWith(expect.objectContaining({ sellerId: 'miora' }));
    expect(daySummary).toHaveBeenLastCalledWith(expect.objectContaining({ sellerId: 'miora' }));
  });

  it("ne propose pas « Moi » à l'administrateur, qui ne vend pas", async () => {
    await render(SALE);

    expect(sellerSelect()?.textContent).not.toMatch(/^\s*Moi\s*$/m);
  });

  const text = (node: Element | null): string =>
    node?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  const tiles = (): HTMLButtonElement[] =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-day-payments button'));

  it('montre pour chaque vente le montant de chaque moyen (VTE-13)', async () => {
    await render({
      ...SALE,
      payments: [
        { paymentMethod: 'CASH', amount: 20000 },
        { paymentMethod: 'MVOLA', amount: 15500 },
      ],
    });

    expect(text(element.querySelector('td.c-payment'))).toBe('Espèces 20 000 Ar MVola 15 500 Ar');
  });

  it('ne garde que les ventes du moyen touché, sans changer les totaux', async () => {
    await render(SALE);

    tiles()[2].click();
    await fixture.whenStable();

    expect(list).toHaveBeenLastCalledWith(
      expect.objectContaining({ paymentMethod: 'MVOLA', page: 1 }),
    );
    expect(tiles()[2].getAttribute('aria-pressed')).toBe('true');
    expect(dayPayments).toHaveBeenCalledTimes(1);

    await chooseSeller('miora');
    expect(dayPayments).toHaveBeenLastCalledWith(expect.objectContaining({ sellerId: 'miora' }));
  });

  it("n'annonce plus l'écran « en construction »", () => {
    expect(SALES_ROUTES.every((route) => route.data?.['underConstruction'] !== true)).toBe(true);
  });
});
