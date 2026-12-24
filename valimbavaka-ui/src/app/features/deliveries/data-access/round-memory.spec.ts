import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { OutboxService } from '../../../core/offline/outbox-service';
import { DeliveryOrderRDto, DriverRoundRDto } from './delivery-models';
import { DeliveryService } from './delivery-service';

const EMPTY_PAGE = { items: [], page: 1, pageSize: 100, totalCount: 0, totalPages: 0 };

function serverOrder(id: string): DeliveryOrderRDto {
  return {
    id,
    number: 'LIV-0001',
    status: 'TO_PREPARE',
    customerName: 'Rasoa',
    customerPhone: '034 12 345 61',
    address: 'Lot II J 1',
    district: null,
    driverId: 'tojo',
    scheduledDate: '2026-11-09',
    stopNumber: 1,
    amount: 8500,
    discountAmount: 0,
    promotionId: null,
    note: null,
    failureReason: null,
    failureNote: null,
    returnTransferId: null,
    paymentMethod: null,
    cancellationReason: null,
    lines: [],
    createdAt: '2026-11-09T05:32:00Z',
    createdBy: 'seller',
    saleId: null,
    saleCancelled: false,
    previousStatus: null,
    updatedAt: '2026-11-09T05:32:00Z',
    version: 0,
  };
}

/** Tournée gardée pour le livreur qui perd le réseau en route (AUTH-05). */
describe('RoundMemory', () => {
  const submit = vi.fn();
  const roundUrl = '/api/v1/deliveries/round';

  const read = (answer: 'ok' | 'panne'): DriverRoundRDto | undefined => {
    let round: DriverRoundRDto | undefined;
    TestBed.inject(DeliveryService)
      .myRound()
      .subscribe({ next: (value) => (round = value), error: () => undefined });
    const request = TestBed.inject(HttpTestingController).expectOne((req) => req.url === roundUrl);
    if (answer === 'ok') {
      request.flush({ ...EMPTY_PAGE, items: [serverOrder('o1')], totalCount: 1, totalPages: 1 });
    } else {
      request.error(new ProgressEvent('error'));
    }
    return round;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: OutboxService, useValue: { submit, pending: () => [] } },
      ],
    });
    TestBed.inject(AuthStore).signIn('jeton', buildUser('DELIVERY_DRIVER'));
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('rend la dernière tournée reçue, avec son heure', () => {
    expect(read('ok')?.lastKnownAt).toBeUndefined();

    const known = read('panne');

    expect(known?.stops.map((stop) => stop.id)).toEqual(['o1']);
    expect(known?.lastKnownAt).toMatch(/^\d{4}-\d{2}-\d{2}T/);
  });

  it('garde « livrée » un arrêt enregistré par le serveur avant la coupure', () => {
    read('ok');
    const body = { ...serverOrder('o1'), status: 'DELIVERED', paymentMethod: 'CASH' };
    submit.mockReturnValue(of({ queued: false, body }));
    TestBed.inject(DeliveryService).markDelivered('o1', 'CASH').subscribe();

    expect(read('panne')?.stops[0].status).toBe('DELIVERED');
  });

  it('ne montre jamais la tournée d’un autre compte', () => {
    read('ok');
    TestBed.inject(AuthStore).signIn('jeton', {
      ...buildUser('DELIVERY_DRIVER'),
      id: 'autre-livreur',
    });

    expect(read('panne')).toBeUndefined();
  });
});
