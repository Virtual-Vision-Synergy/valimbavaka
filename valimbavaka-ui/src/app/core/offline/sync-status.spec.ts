import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { provideTestTranslations } from '../i18n/i18n-testing';
import { ConnectivityService } from './connectivity-service';
import { ToastService } from '../../shared/components/toast/toast-service';
import { AmountGap, OutboxEntry, RecoveredEntry } from './outbox-models';
import { OutboxService } from './outbox-service';
import { formatAriary } from '../../shared/pipes/ariary-pipe';
import { SyncStatus } from './sync-status';

describe('SyncStatus', () => {
  const online = signal(true);
  const pending = signal(0);
  const failed = signal(0);
  const refusal = signal<OutboxEntry | null>(null);
  const gap = signal<AmountGap | null>(null);
  const recovered = signal<RecoveredEntry | null>(null);
  const others = signal<unknown[]>([]);

  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [SyncStatus],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTestTranslations(),
        { provide: ConnectivityService, useValue: { isOnline: online.asReadonly() } },
        {
          provide: OutboxService,
          useValue: {
            pendingCount: pending.asReadonly(),
            failedCount: failed.asReadonly(),
            lastRefusal: refusal.asReadonly(),
            lastGap: gap.asReadonly(),
            recovered: recovered.asReadonly(),
            fromOthers: others.asReadonly(),
          },
        },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(SyncStatus);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    online.set(true);
    pending.set(0);
    failed.set(0);
    refusal.set(null);
    gap.set(null);
    recovered.set(null);
    others.set([]);
  });

  it('should confirm that everything is synchronised when online with nothing pending', async () => {
    const element = await render();

    expect(element.querySelector('[role="status"]')?.textContent).toContain('Synchronisé');
    expect(element.querySelector('a')).toBeNull();
  });

  it('should warn that the user is offline', async () => {
    online.set(false);

    const element = await render();

    expect(element.textContent).toContain('Hors ligne');
  });

  it('should show the number of pending and refused entries', async () => {
    pending.set(3);
    failed.set(1);

    const element = await render();

    expect(element.textContent).toContain('3 saisies en attente');
    expect(element.textContent).toContain('1 saisie à traiter');
  });

  it('should not say everything is sent while another account left an entry on this device', async () => {
    others.set([{}]);

    const element = await render();

    expect(element.textContent).not.toContain('Synchronisé');
    expect(element.querySelector('a')?.textContent).toContain("1 saisie d'un autre compte");
  });

  it('should announce an entry the server did not record while it was replayed', async () => {
    await render();
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');

    refusal.set({
      id: 'e1',
      method: 'POST',
      url: '/api/v1/sales',
      body: {},
      createdAt: 1,
      attempts: 1,
      status: 'FAILED',
      errorMessage: 'Journée déjà clôturée.',
    });
    TestBed.tick();

    expect(show).toHaveBeenCalledWith('sync.refusedToast', {}, 'warning');
  });

  it('should tell when a sale made offline is recorded at another amount than the one paid', async () => {
    await render();
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');

    gap.set({ displayed: 8000, recorded: 10000 });
    TestBed.tick();

    expect(show).toHaveBeenCalledWith(
      'sync.amountGapToast',
      { displayed: formatAriary(8000), recorded: formatAriary(10000) },
      'warning',
    );
  });

  it.each([
    ['an expense from any page', '/api/v1/expenses', '/pos', true],
    ['a sale once the person left the till', '/api/v1/sales', '/sales', true],
    ['a sale on the till, which says it itself', '/api/v1/sales', '/pos', false],
  ])('should tell or not about %s recorded after a reload', async (_, url, page, told) => {
    await render();
    vi.spyOn(TestBed.inject(Router), 'url', 'get').mockReturnValue(page);
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');

    recovered.set({ url, body: {} });
    TestBed.tick();

    expect(show).toHaveBeenCalledTimes(told ? 1 : 0);
  });
});
