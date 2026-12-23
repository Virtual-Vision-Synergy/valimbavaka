import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import {
  InventoryContextRDto,
  InventorySessionRDto,
  InventorySheet,
} from '../../data-access/inventory-models';
import { InventoryService } from '../../data-access/inventory-service';
import { InventoryPage } from './inventory-page';

const session = (id: string, number: string, locationLabel: string): InventorySessionRDto => ({
  id,
  number,
  locationId: `loc-${id}`,
  locationCode: 'STORE',
  locationLabel,
  scope: 'ALL',
  rangeId: null,
  responsibleId: 'user-1',
  responsibleName: 'Hanta Rakoto',
  countDate: '2026-12-23',
  status: 'IN_PROGRESS',
  openedAt: '2026-12-23T06:30:00Z',
  openedBy: 'user-1',
  closedAt: null,
  lineCount: 0,
  gapCount: 0,
  version: 0,
});
const sheet = (from: InventorySessionRDto): InventorySheet => ({
  id: from.id,
  number: from.number,
  locationLabel: from.locationLabel,
  openedAt: '2026-12-23T09:30',
  openedBy: from.responsibleName,
  status: from.status,
  lines: [],
});
const STORE = session('s1', 'INV-0012', 'Boutique');
const WAREHOUSE = session('s2', 'INV-0013', 'Entrepôt');

/** Annulation d'une session oubliée, et choix de l'emplacement quand plusieurs sont en cours de comptage. */
describe('InventoryPage · sessions en cours', () => {
  let fixture: ComponentFixture<InventoryPage>;
  let element: HTMLElement;
  let open: InventorySessionRDto[];
  const current = vi.fn();
  const cancel = vi.fn();

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const button = (text: string): HTMLButtonElement =>
    [...element.querySelectorAll('button')].find((item) =>
      item.textContent?.includes(text),
    ) as HTMLButtonElement;

  const load = async (sessions: InventorySessionRDto[]): Promise<void> => {
    open = sessions;
    current.mockReset().mockImplementation((id?: string) => {
      const chosen = open.find((item) => item.id === id) ?? open[0];
      return of<InventoryContextRDto>({
        session: chosen ? sheet(chosen) : null,
        inProgress: open,
        previous: [],
      });
    });
    cancel.mockReset();
    await TestBed.configureTestingModule({
      imports: [InventoryPage],
      providers: [
        provideHttpClient(),
        provideRouter([]),
        provideTestTranslations(),
        { provide: InventoryService, useValue: { current, cancel } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(InventoryPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await settle();
  };

  const confirmCancel = async (): Promise<void> => {
    const confirm = element.querySelector<HTMLButtonElement>('.confirm .btn-danger');
    confirm?.click();
    await settle();
  };

  // jsdom n'a pas HTMLDialogElement.close : bouchon retiré après chaque test (prototype partagé).
  beforeEach(() => {
    HTMLDialogElement.prototype.close = vi.fn();
  });
  afterEach(() => Reflect.deleteProperty(HTMLDialogElement.prototype, 'close'));

  it('annule la session après confirmation, puis invite à en ouvrir une', async () => {
    await load([STORE]);
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    cancel.mockImplementation(() => {
      open = [];
      return of({ queued: false, body: { ...STORE, status: 'CANCELLED' } });
    });

    await confirmCancel();

    expect(cancel).toHaveBeenCalledWith('s1');
    expect(show).toHaveBeenCalledWith('inventory.cancel.done', { number: 'INV-0012' });
    expect(element.querySelector('.no-session')).not.toBeNull();
  });

  it('affiche le refus du serveur et garde la feuille ouverte', async () => {
    await load([STORE]);
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    cancel.mockReturnValue(throwError(() => new Error('refus')));

    await confirmCancel();

    expect(show).toHaveBeenCalledWith(
      'inventory.cancel.failed',
      expect.objectContaining({ number: 'INV-0012' }),
      'danger',
    );
    expect(element.querySelector('h1')?.textContent).toContain('Boutique');
  });

  it('propose de choisir l’emplacement quand plusieurs sont en cours de comptage', async () => {
    await load([WAREHOUSE, STORE]);
    expect(element.querySelector('h1')?.textContent).toContain('Entrepôt');

    button('Boutique · INV-0012').click();
    await settle();

    expect(current).toHaveBeenLastCalledWith('s1');
    expect(element.querySelector('h1')?.textContent).toContain('Boutique');
  });

  it('n’affiche pas de choix quand une seule session est en cours', async () => {
    await load([STORE]);

    expect(element.querySelector('vvs-filter-chips.sessions')).toBeNull();
  });
});
