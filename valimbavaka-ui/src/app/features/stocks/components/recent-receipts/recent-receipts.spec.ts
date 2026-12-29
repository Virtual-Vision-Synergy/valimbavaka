import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { SupplierReceiptRDto } from '../../data-access/stock-models';
import { StockService } from '../../data-access/stock-service';
import { RecentReceipts } from './recent-receipts';

const RECEIPT = {
  id: 'receipt-1',
  number: 'REC-000012',
  status: 'VALIDATED',
  supplierName: 'Lazaina',
  createdAt: '2026-12-23T08:00:00Z',
  totalCost: 42_000,
  lines: [
    {
      articleId: 'soap',
      articleName: 'Savon coco',
      quantity: 12,
      unitCost: 3500,
      articleCost: 3500,
    },
  ],
  locationId: 'warehouse',
  shortages: [],
} as unknown as SupplierReceiptRDto;

/** STK-06 : l'administrateur annule une réception saisie par erreur, avec un motif obligatoire. */
describe('RecentReceipts', () => {
  const receipts = vi.fn();
  const reverseReceipt = vi.fn();
  const correctReceipt = vi.fn();
  afterEach(() => localStorage.clear());
  let fixture: ComponentFixture<RecentReceipts>;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const open = async (receipt: SupplierReceiptRDto = RECEIPT): Promise<void> => {
    receipts
      .mockReset()
      .mockReturnValue(
        of({ items: [receipt], page: 1, pageSize: 10, totalCount: 25, totalPages: 3 }),
      );
    reverseReceipt.mockReset();
    correctReceipt.mockReset();
    await TestBed.configureTestingModule({
      imports: [RecentReceipts],
      providers: [
        provideTestTranslations(),
        {
          provide: StockService,
          useValue: {
            receipts,
            reverseReceipt,
            correctReceipt,
            stockOf: () => of({ locations: [] }),
          },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(RecentReceipts);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await settle();
  };
  const button = (text: string): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll('button')).find((item) => item.textContent?.includes(text));
  const submit = async (reason: string): Promise<void> => {
    button('Annuler la réception')?.click();
    await settle();
    const input = element.querySelector('#reverse-reason') as HTMLInputElement;
    input.value = reason;
    input.dispatchEvent(new Event('input'));
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await settle();
  };

  it('annule la réception avec son motif, puis relit la liste', async () => {
    await open();
    reverseReceipt.mockReturnValue(of({ queued: false, body: { ...RECEIPT, status: 'REVERSED' } }));

    await submit('  Saisie deux fois ');

    expect(reverseReceipt).toHaveBeenCalledWith('receipt-1', 'Saisie deux fois');
    expect(receipts).toHaveBeenCalledTimes(2);
  });

  it('relit la liste avec le nombre de lignes choisi (SYS-15)', async () => {
    await open();

    const select = element.querySelector('vvs-pagination select') as HTMLSelectElement;
    select.value = '20';
    select.dispatchEvent(new Event('change'));
    await settle();

    expect(receipts).toHaveBeenLastCalledWith({ page: 1, size: 20 });
  });

  it('date une réception faite entre minuit et 3 h du jour de Madagascar', async () => {
    await open({ ...RECEIPT, createdAt: '2026-12-23T21:30:00Z' });

    expect(element.textContent).toContain('24/12/2026');
  });

  it('exige un motif', async () => {
    await open();

    await submit('   ');

    expect(reverseReceipt).not.toHaveBeenCalled();
    expect(element.querySelector('#reverse-reason-error')).not.toBeNull();
  });

  it('affiche le refus quand la marchandise n’est plus en stock', async () => {
    await open();
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    reverseReceipt.mockReturnValue(throwError(() => new Error('refus')));

    await submit('Erreur');

    expect(show).toHaveBeenCalledWith(
      'stocks.receipts.failed',
      expect.objectContaining({ number: 'REC-000012' }),
      'danger',
    );
  });

  it('ne propose plus d’annuler une réception déjà annulée', async () => {
    await open({ ...RECEIPT, status: 'REVERSED' });

    expect(element.querySelector('.line button')).toBeNull();
    expect(element.textContent).toContain('Savon coco × 12');
  });

  it('montre ce qui manque par rapport au bon', async () => {
    await open({
      ...RECEIPT,
      shortages: [
        {
          articleId: 'soap',
          articleCode: 'ART-0001',
          articleName: 'Savon coco',
          orderedQuantity: 50,
          receivedQuantity: 12,
        },
      ],
    });

    expect(element.querySelector('.short')?.textContent).toContain(
      'Savon coco : 12 reçus sur 50 commandés',
    );
  });

  it('corrige une ligne, relit la liste puis propose le nouveau coût', async () => {
    await open();
    const line = { ...RECEIPT.lines[0], unitCost: 4000 };
    correctReceipt.mockReturnValue(of({ queued: false, body: { ...RECEIPT, lines: [line] } }));
    button('Corriger')?.click();
    await settle();
    const type = (selector: string, value: string): void => {
      const field = element.querySelector(selector) as HTMLInputElement;
      field.value = value;
      field.dispatchEvent(new Event('input'));
    };
    type('#correction-cost', '4000');
    type('#correction-reason', 'Facture relue');
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await settle();

    expect(correctReceipt).toHaveBeenCalledWith(
      'receipt-1',
      expect.objectContaining({ unitCost: 4000, quantity: 12 }),
    );
    expect(receipts).toHaveBeenCalledTimes(2);
    expect(element.querySelector('vvs-article-cost-offer')).not.toBeNull();
  });
});
