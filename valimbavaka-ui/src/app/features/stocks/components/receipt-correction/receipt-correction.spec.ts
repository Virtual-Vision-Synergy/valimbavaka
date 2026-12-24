import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { SupplierReceiptRDto } from '../../data-access/stock-models';
import { StockService } from '../../data-access/stock-service';
import { ReceiptCorrection } from './receipt-correction';

const RECEIPT = {
  id: 'receipt-1',
  number: 'REC-000012',
  locationId: 'warehouse',
  lines: [
    {
      articleId: 'soap',
      articleCode: 'ART-1',
      articleName: 'Savon',
      quantity: 100,
      unitCost: 3000,
    },
    { articleId: 'oil', articleCode: 'ART-2', articleName: 'Huile', quantity: 5, unitCost: 8000 },
  ],
} as unknown as SupplierReceiptRDto;

/** STK-07 : corriger une ligne ne bouge que la différence, là où les unités se trouvent encore. */
describe('ReceiptCorrection', () => {
  const correctReceipt = vi.fn();
  const corrected = vi.fn();
  let fixture: ComponentFixture<ReceiptCorrection>;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const type = async (id: string, value: string, event = 'input'): Promise<void> => {
    const field = element.querySelector(`#${id}`) as HTMLInputElement;
    field.value = value;
    field.dispatchEvent(new Event(event));
    await settle();
  };
  const submitButton = (): HTMLButtonElement =>
    element.querySelector('button[type="submit"]') as HTMLButtonElement;

  beforeEach(async () => {
    correctReceipt.mockReset().mockReturnValue(of({ queued: false, body: RECEIPT }));
    corrected.mockReset();
    const locations = [
      { locationId: 'warehouse', code: 'WAREHOUSE', label: 'Entrepôt', quantity: 5 },
      { locationId: 'store', code: 'STORE', label: 'Boutique', quantity: 95 },
    ];
    await TestBed.configureTestingModule({
      imports: [ReceiptCorrection],
      providers: [
        provideTestTranslations(),
        {
          provide: StockService,
          useValue: { correctReceipt, stockOf: () => of({ locations }) },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(ReceiptCorrection);
    fixture.componentRef.setInput('receipt', RECEIPT);
    fixture.componentInstance.corrected.subscribe(corrected);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await settle();
  });

  it('part des valeurs enregistrées et ne permet pas d’enregistrer sans changement', () => {
    expect(element.querySelector<HTMLInputElement>('#correction-quantity')?.value).toBe('100');
    expect(submitButton().disabled).toBe(true);
    expect(element.querySelector('#correction-location')).toBeNull();
  });

  it('retire la différence de la boutique quand l’entrepôt n’en a plus assez', async () => {
    await type('correction-quantity', '10');
    await type('correction-reason', ' Un zéro de trop ');

    expect(element.textContent).toContain('90 de moins en stock');
    expect(element.querySelector<HTMLSelectElement>('#correction-location')?.value).toBe('store');
    submitButton().click();
    await settle();

    expect(correctReceipt).toHaveBeenCalledWith('receipt-1', {
      articleId: 'soap',
      quantity: 10,
      unitCost: 3000,
      locationId: 'store',
      reason: 'Un zéro de trop',
    });
    expect(corrected).toHaveBeenCalledWith(RECEIPT);
  });

  it('bloque un emplacement qui ne contient plus assez d’unités', async () => {
    await type('correction-quantity', '10');
    await type('correction-location', 'warehouse', 'change');

    expect(element.querySelector('#correction-location-error')?.textContent).toContain('Entrepôt');
    expect(submitButton().disabled).toBe(true);
  });

  it('reprend les valeurs de l’autre article choisi', async () => {
    await type('correction-article', 'oil', 'change');

    expect(element.querySelector<HTMLInputElement>('#correction-quantity')?.value).toBe('5');
    expect(element.querySelector<HTMLInputElement>('#correction-cost')?.value).toBe('8000');
  });

  it('exige un motif', async () => {
    await type('correction-cost', '3200');
    submitButton().click();
    await settle();

    expect(correctReceipt).not.toHaveBeenCalled();
    expect(element.querySelector('#correction-reason-error')).not.toBeNull();
  });

  it('affiche le refus du serveur et garde la saisie', async () => {
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    correctReceipt.mockReturnValue(throwError(() => new Error('refus')));
    await type('correction-cost', '3200');
    await type('correction-reason', 'Erreur');
    submitButton().click();
    await settle();

    expect(show).toHaveBeenCalledWith('stocks.correction.failed', expect.anything(), 'danger');
    expect(corrected).not.toHaveBeenCalled();
  });
});
