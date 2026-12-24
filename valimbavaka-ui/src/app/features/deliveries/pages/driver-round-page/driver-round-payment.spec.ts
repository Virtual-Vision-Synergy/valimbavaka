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
import { DriverRoundPage, UNDO_DELAY_MS } from './driver-round-page';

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

const ROUND = toDriverRound(
  [order(1, 'Rakoto Be', 'DELIVERED'), order(2, 'Rasoa Vola'), order(3, 'Hery Andry', 'ON_ROUND')],
  DRIVER,
  '2026-11-09',
);

describe('DriverRoundPage : paiement et retards (LIV-09)', () => {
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

  /** jsdom n'ouvre pas les <dialog> modales : on simule l'ouverture de la feuille « Échec ». */
  const stubDialog = (): void => {
    HTMLDialogElement.prototype.showModal = vi.fn();
    HTMLDialogElement.prototype.close = vi.fn();
  };

  /** Le prototype est partagé entre les fichiers de test : les bouchons sont retirés après chaque test. */
  afterEach(() => {
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'showModal');
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
  });

  const text = (selector: string): string =>
    element.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  it('ne marque rien tant que le livreur n’a pas dit comment le client a payé (LIV-09)', async () => {
    await open(ROUND);

    element.querySelector<HTMLButtonElement>('.next .deliver')?.click();
    fixture.detectChanges();
    expect(text('vvs-delivery-payment-sheet h2')).toBe('Comment le client a-t-il payé ?');
    element.querySelector<HTMLButtonElement>('vvs-delivery-payment-sheet .back')?.click();
    fixture.detectChanges();

    expect(element.querySelector('vvs-delivery-payment-sheet')).toBeNull();
    expect(text('.next h2')).toBe('Rasoa Vola');
    expect(updateStatus).not.toHaveBeenCalled();
  });

  it('sépare en fin de tournée les espèces à rapporter du MVola et de l’Orange Money', async () => {
    const paid = (stop: number, paymentMethod: DeliveryOrderRDto['paymentMethod']) => ({
      ...order(stop, `Client ${stop}`, 'DELIVERED'),
      paymentMethod,
    });
    await open(
      toDriverRound([paid(1, 'CASH'), paid(2, null), paid(3, 'MVOLA')], DRIVER, '2026-11-09'),
    );

    expect(text('.finished')).toContain('en espèces à rapporter à la boutique');
    expect(element.querySelector('.finished p')?.textContent).toContain(formatAriary(25500));
    expect(element.querySelector('.mobile-money')?.textContent).toContain(formatAriary(25500));
  });

  it('met en tête une commande en retard avec son jour prévu', async () => {
    const late = { ...order(4, 'Voahangy'), scheduledDate: '2026-11-08' };
    await open(toDriverRound([order(2, 'Rasoa Vola'), late], DRIVER, '2026-11-09'));

    expect(text('.next h2')).toBe('Voahangy');
    expect(text('.next .late')).toBe('En retard · prévue le 08/11/2026');
    expect(text('.next .eyebrow')).toBe('Prochain arrêt · 1/2');
  });

  it('dit au serveur que les articles d’un échec ne sont pas partis', async () => {
    stubDialog();
    await open(ROUND);
    vi.useFakeTimers();
    try {
      element.querySelector<HTMLButtonElement>('.next .fail')?.click();
      fixture.detectChanges();
      element.querySelector<HTMLInputElement>('dialog .stayed input')?.click();
      element.querySelector('dialog form')?.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }

    expect(updateStatus).toHaveBeenCalledWith('order-2', {
      status: 'FAILED',
      failureReason: 'ABSENT',
      note: null,
      goodsLeft: false,
    });
  });
});
