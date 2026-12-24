import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ConnectivityService } from '../../../../core/offline/connectivity-service';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { toDriverRound } from '../../data-access/delivery-mapping';
import { DriverRoundRDto } from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { DriverRoundPage } from './driver-round-page';

const ROUND: DriverRoundRDto = toDriverRound(
  [],
  { id: 'tojo', firstName: 'Tojo', lastName: 'Nirina' },
  '2026-11-09',
);
const KNOWN: DriverRoundRDto = { ...ROUND, lastKnownAt: '2026-11-09T11:32:00Z' };

/** Tournée rouverte pendant une coupure (AUTH-05). */
describe('DriverRoundPage hors ligne', () => {
  const isOnline = signal(false);
  const pendingCount = signal(0);
  const myRound = vi.fn();
  let fixture: ComponentFixture<DriverRoundPage>;
  let element: HTMLElement;

  beforeEach(async () => {
    isOnline.set(false);
    pendingCount.set(0);
    myRound.mockReset().mockReturnValue(of(KNOWN));
    await TestBed.configureTestingModule({
      imports: [DriverRoundPage],
      providers: [
        provideTestTranslations(),
        { provide: DeliveryService, useValue: { myRound } },
        { provide: OutboxService, useValue: { pendingCount } },
        { provide: ConnectivityService, useValue: { isOnline } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(DriverRoundPage);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  it('dit que la tournée affichée est la dernière connue, et la relit à la demande', async () => {
    expect(element.textContent).toContain('Dernière tournée connue, reçue à 14:32');

    myRound.mockReturnValue(of(ROUND));
    element.querySelector<HTMLButtonElement>('.retry')?.click();
    await fixture.whenStable();

    expect(element.textContent).not.toContain('Dernière tournée connue');
  });

  it('relit la tournée au retour du réseau', async () => {
    myRound.mockReturnValue(of(ROUND));
    isOnline.set(true);
    await fixture.whenStable();

    expect(myRound).toHaveBeenCalledTimes(2);
    expect(element.textContent).not.toContain('Dernière tournée connue');
  });

  it('attend la fin de l’envoi des saisies avant de relire la tournée', async () => {
    pendingCount.set(1);
    isOnline.set(true);
    await fixture.whenStable();

    expect(myRound).toHaveBeenCalledTimes(1);
  });
});
