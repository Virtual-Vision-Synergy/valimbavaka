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
  lines: [{ articleId: 'soap', articleName: 'Savon coco', quantity: 12 }],
} as unknown as SupplierReceiptRDto;

/** STK-06 : l'administrateur annule une réception saisie par erreur, avec un motif obligatoire. */
describe('RecentReceipts', () => {
  const recentReceipts = vi.fn();
  const reverseReceipt = vi.fn();
  let fixture: ComponentFixture<RecentReceipts>;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const open = async (receipt: SupplierReceiptRDto = RECEIPT): Promise<void> => {
    recentReceipts.mockReset().mockReturnValue(of({ items: [receipt] }));
    reverseReceipt.mockReset();
    await TestBed.configureTestingModule({
      imports: [RecentReceipts],
      providers: [
        provideTestTranslations(),
        { provide: StockService, useValue: { recentReceipts, reverseReceipt } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(RecentReceipts);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await settle();
  };
  const submit = async (reason: string): Promise<void> => {
    element.querySelector<HTMLButtonElement>('.line button')?.click();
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
    expect(recentReceipts).toHaveBeenCalledTimes(2);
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
});
