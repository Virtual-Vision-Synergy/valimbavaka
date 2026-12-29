import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { toDriverRound } from '../../data-access/delivery-mapping';
import {
  DeliveryOrderRDto,
  DeliveryOrderStatus,
  DeliveryStatusWDto,
  DriverRoundRDto,
} from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { DriverRoundPage } from './driver-round-page';

const DRIVER = { id: 'tojo', firstName: 'Tojo', lastName: 'Nirina' };

function order(
  stopNumber: number,
  customerName: string,
  status: DeliveryOrderStatus = 'TO_PREPARE',
): DeliveryOrderRDto {
  return {
    id: `order-${stopNumber}`,
    number: `LIV-000${stopNumber}`,
    status,
    customerName,
    customerPhone: `034 12 345 6${stopNumber}`,
    address: `Lot II J ${stopNumber}, rue Pasteur`,
    district: 'Ivandry',
    driverId: DRIVER.id,
    scheduledDate: '2026-11-09',
    stopNumber,
    amount: 8500 * stopNumber,
    discountAmount: 0,
    promotionId: null,
    note: null,
    failureReason: null,
    failureNote: null,
    returnTransferId: null,
    paymentMethod: null,
    cancellationReason: null,
    lines: [
      {
        articleId: 'soap',
        articleName: 'Savon noir',
        quantity: stopNumber,
        unitPrice: 8500,
        amount: 8500 * stopNumber,
      },
    ],
    createdAt: '2026-11-09T05:32:00Z',
    createdBy: 'seller',
    saleId: null,
    saleCancelled: false,
    previousStatus: null,
    updatedAt: '2026-11-09T05:32:00Z',
    version: 0,
  };
}

describe('DriverRoundPage : ordre des arrêts et argent encaissé (LIV-10)', () => {
  let fixture: ComponentFixture<DriverRoundPage>;
  let element: HTMLElement;
  const pendingCount = signal(0);
  const myRound = vi.fn<() => Observable<DriverRoundRDto>>();
  const updateStatus = vi.fn<(id: string, change: DeliveryStatusWDto) => Observable<string>>();

  const open = async (round: DriverRoundRDto): Promise<void> => {
    pendingCount.set(0);
    myRound.mockReset().mockReturnValue(of(round));
    updateStatus.mockReset().mockReturnValue(of('order-2'));
    await TestBed.configureTestingModule({
      imports: [DriverRoundPage],
      providers: [
        provideTestTranslations(),
        { provide: DeliveryService, useValue: { myRound, updateStatus } },
        { provide: OutboxService, useValue: { pendingCount } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('DELIVERY_DRIVER'));
    fixture = TestBed.createComponent(DriverRoundPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await fixture.whenStable();
  };

  const text = (selector: string): string =>
    element.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  const later = (): string[] =>
    [...element.querySelectorAll('.later li strong')].map((name) => name.textContent?.trim() ?? '');

  const choose = (name: string): void => {
    element
      .querySelector<HTMLButtonElement>(`.later button[aria-label="Faire maintenant : ${name}"]`)
      ?.click();
    fixture.detectChanges();
  };

  const ROUND_OF_THREE = toDriverRound(
    [order(1, 'Rakoto Be'), order(2, 'Rasoa Vola'), order(3, 'Hery Andry')],
    DRIVER,
    '2026-11-09',
  );

  it('laisse le livreur faire un autre arrêt avant le premier', async () => {
    await open(ROUND_OF_THREE);

    choose('Hery Andry');

    expect(text('.next h2')).toBe('Hery Andry');
    expect(document.activeElement).toBe(element.querySelector('.next h2'));
    expect(later()).toEqual(['Rakoto Be', 'Rasoa Vola']);
  });

  it('enregistre l’arrêt choisi, puis reprend l’ordre de la tournée', async () => {
    await open(ROUND_OF_THREE);

    choose('Hery Andry');
    element.querySelector<HTMLButtonElement>('.next .deliver')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.choice')?.click();
    fixture.detectChanges();
    window.dispatchEvent(new Event('pagehide'));

    expect(updateStatus).toHaveBeenCalledWith(
      'order-3',
      expect.objectContaining({ status: 'DELIVERED' }),
    );
    expect(text('.next h2')).toBe('Rakoto Be');
    expect(later()).toEqual(['Rasoa Vola']);
  });

  it('retire de « Encaissé » et de l’argent à rapporter une vente annulée depuis', async () => {
    await open(
      toDriverRound(
        [
          { ...order(1, 'Rakoto Be', 'DELIVERED'), paymentMethod: 'CASH' },
          { ...order(2, 'Rasoa Vola', 'DELIVERED'), paymentMethod: 'CASH', saleCancelled: true },
          { ...order(3, 'Hery Andry', 'DELIVERED'), paymentMethod: 'MVOLA', saleCancelled: true },
        ],
        DRIVER,
        '2026-11-09',
      ),
    );

    expect(text('.finished')).toContain(formatAriary(8500).replace(/\s+/g, ' '));
    expect(element.querySelector('.mobile-money')).toBeNull();
  });
});
