import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { ConnectivityService } from '../../../../core/offline/connectivity-service';
import { OutboxEntry } from '../../../../core/offline/outbox-models';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { SyncPage } from './sync-page';

describe('SyncPage', () => {
  const failed = signal<OutboxEntry[]>([]);
  const pending = signal<OutboxEntry[]>([]);
  const fromOthers = signal<OutboxEntry[]>([]);
  const online = signal(true);
  const syncing = signal(false);
  const retry = vi.fn();
  const discard = vi.fn();
  const sendNow = vi.fn();
  const canDiscard = vi.fn();
  const show = vi.fn();

  const entry = (overrides: Partial<OutboxEntry> = {}): OutboxEntry => ({
    id: 'e1',
    method: 'PUT',
    url: '/api/v1/suppliers/0195f0a0-0000-7000-8000-0000000000b1',
    body: {},
    createdAt: Date.UTC(2026, 10, 7, 9, 30),
    attempts: 1,
    status: 'FAILED',
    errorMessage: 'La fiche a été modifiée par un autre utilisateur.',
    ...overrides,
  });

  async function renderFixture(): Promise<ComponentFixture<SyncPage>> {
    const fixture = await renderFixtureWithoutWaiting();
    await fixture.whenStable();
    return fixture;
  }

  async function renderFixtureWithoutWaiting(): Promise<ComponentFixture<SyncPage>> {
    await TestBed.configureTestingModule({
      imports: [SyncPage],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
        { provide: ConnectivityService, useValue: { isOnline: online.asReadonly() } },
        { provide: ToastService, useValue: { show } },
        {
          provide: OutboxService,
          useValue: {
            failed: failed.asReadonly(),
            pending: pending.asReadonly(),
            isSyncing: syncing.asReadonly(),
            fromOthers: fromOthers.asReadonly(),
            retry,
            discard,
            sendNow,
            canDiscard,
          },
        },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(SyncPage);
    fixture.detectChanges();
    return fixture;
  }

  async function render(): Promise<HTMLElement> {
    return (await renderFixture()).nativeElement as HTMLElement;
  }

  const button = (element: HTMLElement, selector: string, label: string): HTMLButtonElement => {
    const found = Array.from(element.querySelectorAll<HTMLButtonElement>(selector)).find((b) =>
      b.textContent?.includes(label),
    );
    if (!found) {
      throw new Error(`button « ${label} » not found`);
    }
    return found;
  };

  beforeEach(() => {
    failed.set([]);
    pending.set([]);
    fromOthers.set([]);
    sendNow.mockReset().mockResolvedValue(undefined);
    canDiscard.mockReset().mockReturnValue(true);
    online.set(true);
    syncing.set(false);
    retry.mockReset().mockResolvedValue(undefined);
    discard.mockReset().mockResolvedValue(undefined);
    show.mockReset();
  });

  it('should tell the user that everything is synchronised when nothing failed', async () => {
    const element = await render();

    expect(element.textContent).toContain('Tout est enregistré');
    expect(element.querySelector('table')).toBeNull();
  });

  it('should show how many entries are pending and to be handled', async () => {
    failed.set([entry()]);
    pending.set([entry({ id: 'p1', status: 'PENDING' }), entry({ id: 'p2', status: 'PENDING' })]);

    const element = await render();

    expect(element.querySelector('header')?.textContent).toContain('2 saisies en attente');
    expect(element.querySelector('header')?.textContent).toContain('1 saisie à traiter');
  });

  it('should say what each entry is, its time and why it was not recorded, without any address', async () => {
    failed.set([
      entry({
        method: 'POST',
        url: '/api/v1/sales',
        body: { lines: [{ articleId: 'soap', quantity: 2 }] },
        summary: { lines: [{ name: 'Savon coco', quantity: 2 }], amount: 24000 },
        errorMessage: 'Stock insuffisant.',
      }),
    ]);

    const element = await render();
    const row = element.querySelector('tbody tr')?.textContent ?? '';

    expect(row).toContain('Vente : 2 × Savon coco');
    expect(row).toMatch(/24\s000/);
    expect(row).toContain('07/11/2026');
    expect(row).toContain('Stock insuffisant.');
    expect(element.textContent).not.toContain('/api/');
  });

  it('should read the names of the articles from the server when the sale came without them', async () => {
    pending.set([
      entry({
        status: 'PENDING',
        method: 'POST',
        url: '/api/v1/sales',
        body: { lines: [{ articleId: 'soap', quantity: 2 }] },
      }),
    ]);
    const fixture = await renderFixtureWithoutWaiting();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Vente : 2 articles');

    TestBed.inject(HttpTestingController)
      .expectOne('/api/v1/sales/form')
      .flush({ articles: [{ id: 'soap', name: 'Savon coco' }] });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element.textContent).toContain('Vente : 2 × Savon coco');
  });

  it('should offer to count a late sale today, after a confirmation, rather than resend it as is', async () => {
    failed.set([entry({ method: 'POST', url: '/api/v1/sales', errorCode: 'LATE_ENTRY' })]);
    const fixture = await renderFixture();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('tbody')?.textContent).not.toContain('Renvoyer');

    button(element, 'tbody button', "Compter sur aujourd'hui").click();
    await fixture.whenStable();
    expect(element.querySelector('dialog')?.textContent).toContain('07/11/2026');
    expect(retry).not.toHaveBeenCalled();
    button(element, 'dialog button', "Compter sur aujourd'hui").click();

    await vi.waitFor(() => expect(retry).toHaveBeenCalledWith('e1', true));
  });

  it('should only let the user abandon a late step of another day', async () => {
    failed.set([
      entry({ method: 'POST', url: '/api/v1/days/closing/lock', errorCode: 'LATE_ENTRY' }),
    ]);

    const element = await render();

    expect(element.querySelector('tbody')?.textContent).toContain('Clôture de la journée');
    expect(element.querySelectorAll('tbody button')).toHaveLength(1);
  });

  it('should send the pending entries at once on demand', async () => {
    pending.set([entry({ status: 'PENDING' })]);
    const element = await render();

    button(element, 'button', 'Essayer maintenant').click();

    expect(sendNow).toHaveBeenCalled();
  });

  it('should show the entries of another account with its name, without an action when not allowed', async () => {
    canDiscard.mockReturnValue(false);
    fromOthers.set([entry({ ownerName: 'Hanta Rabe', status: 'PENDING' })]);

    const element = await render();

    expect(element.textContent).toContain("Saisies d'autres comptes sur ce poste");
    expect(element.textContent).toContain('Hanta Rabe');
    expect(element.querySelectorAll('tbody button')).toHaveLength(0);
  });

  it('should explain that no reason was given when the server sent none', async () => {
    failed.set([entry({ errorMessage: undefined })]);

    const element = await render();

    expect(element.textContent).toContain('Motif non communiqué par le serveur.');
  });

  it('should list pending entries read-only with their last transient error', async () => {
    pending.set([
      entry({
        id: 'p1',
        status: 'PENDING',
        errorCode: 'RATE_LIMITED',
        errorMessage: 'Serveur indisponible.',
      }),
      entry({ id: 'p2', status: 'PENDING' }),
    ]);

    const element = await render();

    expect(element.textContent).toContain("Saisies en attente d'envoi");
    expect(element.textContent).toContain('Dernière tentative : Serveur indisponible.');
    expect(element.textContent).toContain('Serveur injoignable au dernier essai.');
    expect(element.querySelectorAll('tbody button')).toHaveLength(0);
  });

  it('should resend a refused entry and confirm it to the user', async () => {
    failed.set([entry()]);
    const element = await render();

    button(element, 'tbody button', 'Renvoyer').click();
    await vi.waitFor(() => expect(show).toHaveBeenCalled());

    expect(retry).toHaveBeenCalledWith('e1');
    expect(show).toHaveBeenCalledWith('sync.page.retried', {}, 'info');
  });

  it('should warn that a resent entry waits for the network when offline', async () => {
    online.set(false);
    failed.set([entry()]);
    const element = await render();

    button(element, 'tbody button', 'Renvoyer').click();
    await vi.waitFor(() => expect(show).toHaveBeenCalled());

    expect(show).toHaveBeenCalledWith('sync.page.retriedOffline', {}, 'info');
  });

  it('should not resend while a synchronisation is running', async () => {
    syncing.set(true);
    failed.set([entry()]);

    const element = await render();

    expect(button(element, 'tbody button', 'Renvoyer').disabled).toBe(true);
  });

  it('should ask for confirmation before abandoning an entry', async () => {
    failed.set([entry()]);
    const fixture = await renderFixture();
    const element = fixture.nativeElement as HTMLElement;

    button(element, 'tbody button', 'Abandonner').click();
    await fixture.whenStable();

    expect(element.querySelector('dialog')?.textContent).toContain('Abandonner cette saisie ?');
    expect(discard).not.toHaveBeenCalled();
  });

  it('should drop an entry once the user confirms the abandon', async () => {
    failed.set([entry()]);
    const fixture = await renderFixture();
    const element = fixture.nativeElement as HTMLElement;

    button(element, 'tbody button', 'Abandonner').click();
    await fixture.whenStable();
    button(element, 'dialog button', 'Abandonner').click();
    await vi.waitFor(() => expect(show).toHaveBeenCalledWith('sync.page.discarded'));

    expect(discard).toHaveBeenCalledWith('e1', 'Fiche fournisseur');
  });

  it('should keep the entry when the user cancels the abandon', async () => {
    failed.set([entry()]);
    const fixture = await renderFixture();
    const element = fixture.nativeElement as HTMLElement;

    button(element, 'tbody button', 'Abandonner').click();
    await fixture.whenStable();
    button(element, 'dialog button', 'Annuler').click();
    await fixture.whenStable();

    expect(discard).not.toHaveBeenCalled();
    expect(element.querySelector('dialog')).toBeNull();
  });
});
