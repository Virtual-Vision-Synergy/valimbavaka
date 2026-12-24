import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import axe from 'axe-core';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ApiError } from '../../../../core/http/problem-detail';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { ToastService } from '../../../../shared/components/toast/toast-service';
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

const PAID_IN_CASH: DeliveryStatusWDto = {
  status: 'DELIVERED',
  failureReason: null,
  note: null,
  paymentMethod: 'CASH',
};

const ROUND = toDriverRound(
  [order(1, 'Rakoto Be', 'DELIVERED'), order(2, 'Rasoa Vola'), order(3, 'Hery Andry', 'ON_ROUND')],
  DRIVER,
  '2026-11-09',
);

describe('DriverRoundPage', () => {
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

  /** jsdom n'ouvre pas les <dialog> modales : la feuille « Échec » reste dans le DOM, on simule l'ouverture. */
  const stubDialog = (): void => {
    HTMLDialogElement.prototype.showModal = vi.fn();
    HTMLDialogElement.prototype.close = vi.fn();
  };

  /** Le prototype est partagé entre les fichiers de test : les bouchons sont retirés après chaque test. */
  afterEach(() => {
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'showModal');
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
  });

  /** Choisit le motif par son libellé visible, comme le livreur. */
  const reportFailure = (reasonLabel: string, note: string): void => {
    element.querySelector<HTMLButtonElement>('.next .fail')?.click();
    fixture.detectChanges();
    const reason = Array.from(
      element.querySelectorAll<HTMLLabelElement>('dialog label.reason'),
    ).find((label) => label.textContent?.trim() === reasonLabel);
    reason?.querySelector('input')?.click();
    const textarea = element.querySelector<HTMLTextAreaElement>('dialog textarea');
    if (textarea) {
      textarea.value = note;
      textarea.dispatchEvent(new Event('input'));
    }
    element.querySelector('dialog form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  /** « Livré et encaissé », puis la façon de payer par son libellé visible. */
  const deliverPaidBy = (label: string): void => {
    element.querySelector<HTMLButtonElement>('.next .deliver')?.click();
    fixture.detectChanges();
    const choice = [...element.querySelectorAll<HTMLButtonElement>('.choice')].find(
      (button) => button.querySelector('strong')?.textContent?.trim() === label,
    );
    choice?.click();
    fixture.detectChanges();
  };

  const text = (selector: string): string =>
    element.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  it('met en avant le premier arrêt à faire avec client, adresse, téléphone et montant à encaisser', async () => {
    await open(ROUND);

    expect(myRound).toHaveBeenCalledOnce();
    expect(text('.next h2')).toBe('Rasoa Vola');
    expect(text('.next .address')).toBe('Ivandry, Lot II J 2, rue Pasteur');
    expect(text('.next .phone')).toBe('034 12 345 62');
    expect(element.querySelector('.next .contact a')?.getAttribute('href')).toBe('tel:0341234562');
    expect(element.querySelector('.next .amount strong')?.textContent?.trim()).toBe(
      formatAriary(17000),
    );
    expect(text('.next vvs-delivery-articles')).toContain('2 × Savon noir');
  });

  it('montre l’erreur et « Réessayer » quand la tournée ne se charge pas, puis la tournée', async () => {
    await open(ROUND);
    myRound.mockReturnValueOnce(throwError(() => new ApiError(0, undefined, 'réseau coupé')));
    pendingCount.set(1);
    await fixture.whenStable();
    pendingCount.set(0);
    await fixture.whenStable();

    const retry = element.querySelector<HTMLButtonElement>('vvs-list-state button');
    expect(retry?.textContent).toContain('Réessayer');
    retry?.click();
    await fixture.whenStable();

    expect(text('.next')).toContain('Rasoa Vola');
  });

  it('liste les arrêts suivants dans l’ordre avec leur adresse, leur téléphone et leur montant', async () => {
    await open(ROUND);

    const later = [...element.querySelectorAll('.later li')];
    expect(later).toHaveLength(1);
    expect(later[0].textContent).toContain('Hery Andry');
    expect(later[0].textContent).toContain('Ivandry, Lot II J 3, rue Pasteur');
    expect(later[0].querySelector('a.tel')?.getAttribute('href')).toBe('tel:0341234563');
    expect(later[0].textContent).toContain(formatAriary(25500));
    expect(text('.tiles .tile:first-child dd')).toBe('1/3');
  });

  it('marque l’arrêt livré d’un geste et ne l’envoie qu’après le délai d’annulation', async () => {
    await open(ROUND);
    vi.useFakeTimers();
    try {
      deliverPaidBy('Espèces');
      expect(text('.next h2')).toBe('Hery Andry');
      expect(text('.tiles .tile:first-child dd')).toBe('2/3');
      expect(updateStatus).not.toHaveBeenCalled();

      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }

    expect(updateStatus).toHaveBeenCalledOnce();
    expect(updateStatus).toHaveBeenCalledWith('order-2', PAID_IN_CASH);
  });

  it('n’envoie rien si le livreur annule « Livrée » pendant le délai', async () => {
    await open(ROUND);
    vi.useFakeTimers();
    try {
      deliverPaidBy('Espèces');
      element.querySelector<HTMLButtonElement>('.undo-btn')?.click();
      fixture.detectChanges();
      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }

    expect(updateStatus).not.toHaveBeenCalled();
    expect(text('.next h2')).toBe('Rasoa Vola');
  });

  it('envoie tout de suite la saisie en attente quand la page est masquée (onglet fermé)', async () => {
    await open(ROUND);
    vi.useFakeTimers();
    try {
      deliverPaidBy('Espèces');

      window.dispatchEvent(new Event('pagehide'));
    } finally {
      vi.useRealTimers();
    }

    expect(updateStatus).toHaveBeenCalledWith('order-2', PAID_IN_CASH);
  });

  it('relit la tournée quand la file hors ligne se vide au retour du réseau', async () => {
    await open(ROUND);
    pendingCount.set(2);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(myRound).toHaveBeenCalledOnce();

    pendingCount.set(0);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(myRound).toHaveBeenCalledTimes(2);
  });

  it('ne relit pas la tournée tant qu’aucune saisie n’a attendu le réseau', async () => {
    await open(ROUND);

    pendingCount.set(0);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(myRound).toHaveBeenCalledOnce();
  });

  it('annonce un « Livrée » refusé par le serveur et relit la tournée', async () => {
    await open(ROUND);
    const message = 'La journée du 09/11/2026 n’est pas ouverte.';
    updateStatus.mockReturnValue(throwError(() => new ApiError(409, 'CONFLICT', message)));
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    vi.useFakeTimers();
    try {
      deliverPaidBy('Espèces');
      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }
    fixture.detectChanges();
    await fixture.whenStable();

    expect(show).toHaveBeenCalledWith(
      'deliveries.driver.refusedToast',
      { name: 'Rasoa Vola', message },
      'danger',
    );
    expect(myRound).toHaveBeenCalledTimes(2);
  });

  it('annonce une journée sans arrêt plutôt qu’une tournée terminée', async () => {
    await open({ ...ROUND, stops: [] });

    expect(text('.empty h2')).toBe("Aucun arrêt aujourd'hui");
    expect(element.querySelector('.next')).toBeNull();
  });

  it('envoie l’échec avec son motif et son commentaire une fois le délai d’annulation passé', async () => {
    stubDialog();
    await open(ROUND);
    vi.useFakeTimers();
    try {
      reportFailure('Colis refusé', '  Le client a changé d’avis  ');
      expect(updateStatus).not.toHaveBeenCalled();
      expect(text('.next h2')).toBe('Hery Andry');

      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }

    expect(updateStatus).toHaveBeenCalledOnce();
    expect(updateStatus).toHaveBeenCalledWith('order-2', {
      status: 'FAILED',
      failureReason: 'REFUSED',
      note: 'Le client a changé d’avis',
    });
  });

  it('annonce un échec refusé par le serveur et relit la tournée', async () => {
    stubDialog();
    await open(ROUND);
    const message = 'La livraison ne peut pas passer de « livrée » à « en échec ».';
    updateStatus.mockReturnValue(throwError(() => new ApiError(409, 'CONFLICT', message)));
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    vi.useFakeTimers();
    try {
      reportFailure('Client absent', '');
      vi.advanceTimersByTime(UNDO_DELAY_MS);
    } finally {
      vi.useRealTimers();
    }
    fixture.detectChanges();
    await fixture.whenStable();

    expect(show).toHaveBeenCalledWith(
      'deliveries.driver.refusedToast',
      { name: 'Rasoa Vola', message },
      'danger',
    );
    expect(myRound).toHaveBeenCalledTimes(2);
  });

  it('n’a aucune violation d’accessibilité détectable', async () => {
    await open(ROUND);
    document.body.appendChild(element);

    const results = await axe.run(element, {
      runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
      rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
    });

    expect(results.violations.map((violation) => violation.id)).toEqual([]);
    element.remove();
  });
});
