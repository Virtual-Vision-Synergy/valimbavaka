import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { PageQuery } from '../../../../shared/models/page-response';
import { PRODUCTION_FIXTURE } from '../../data-access/production-fixtures';
import { LotCostRDto, LotRDto, ProductionBatchRDto } from '../../data-access/production-models';
import { ProductionService } from '../../data-access/production-service';
import { ProductionPage } from './production-page';

type Answer = Observable<SubmitResult<ProductionBatchRDto>>;

const lot = (id: string, status: LotRDto['status']): LotRDto => ({
  id,
  number: id.toUpperCase(),
  date: '2026-11-07',
  articleName: 'Savon noir',
  quantity: 30,
  operator: 'Soa Rakoto',
  status,
});

const LOTS: readonly LotRDto[] = [
  lot('lot-00001', 'DRAFT'),
  lot('lot-00002', 'CURING'),
  lot('lot-00003', 'VALIDATED'),
];

const answer = (status: ProductionBatchRDto['status']): Answer =>
  of({ queued: false, body: { status } as ProductionBatchRDto });

/** PRD-03 : statut visible sur chaque lot et modifiable jusqu'à « Terminé ». */
describe('ProductionPage — statut des lots', () => {
  let fixture: ComponentFixture<ProductionPage>;
  const startLot = vi.fn<(id: string) => Answer>();
  const completeLot = vi.fn<(id: string) => Answer>();
  const cost = vi.fn<(id: string) => Observable<LotCostRDto>>();
  const lots = vi.fn((query: PageQuery) =>
    of({ items: LOTS, page: query.page, pageSize: query.size, totalCount: 25, totalPages: 3 }),
  );

  const open = async (role: 'ADMIN' | 'SELLER' | 'DELIVERY_DRIVER'): Promise<HTMLElement> => {
    await TestBed.configureTestingModule({
      imports: [ProductionPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        {
          provide: ProductionService,
          useValue: {
            context: () => of(PRODUCTION_FIXTURE),
            lots,
            startLot,
            completeLot,
            cost,
          },
        },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(ProductionPage);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  };

  const row = (element: HTMLElement, number: string): HTMLElement =>
    Array.from(element.querySelectorAll<HTMLElement>('.lots li')).find((item) =>
      item.textContent?.includes(number),
    ) as HTMLElement;

  const button = (element: HTMLElement, label: string): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (item) => item.textContent?.trim() === label,
    );

  const confirm = (element: HTMLElement): void =>
    button(element.querySelector('vvs-confirm-dialog') as HTMLElement, 'Terminer le lot')?.click();

  beforeEach(() => {
    lots.mockClear();
    startLot.mockReset();
    completeLot.mockReset();
    cost.mockReset();
  });

  it('affiche le statut de chaque lot : Planifié, En cours, Terminé', async () => {
    const element = await open('SELLER');

    expect(row(element, 'LOT-00001').textContent).toContain('Planifié');
    expect(row(element, 'LOT-00002').textContent).toContain('En cours');
    expect(row(element, 'LOT-00003').textContent).toContain('Terminé');
  });

  it('propose Démarrer et Terminer sur un lot planifié, Terminer seul sur un lot en cours, rien sur un lot terminé', async () => {
    const element = await open('SELLER');

    expect(button(row(element, 'LOT-00001'), 'Démarrer')?.getAttribute('aria-label')).toBe(
      'Démarrer le lot LOT-00001',
    );
    expect(button(row(element, 'LOT-00001'), 'Terminer')).toBeDefined();
    expect(button(row(element, 'LOT-00002'), 'Démarrer')).toBeUndefined();
    expect(button(row(element, 'LOT-00002'), 'Terminer')).toBeDefined();
    expect(row(element, 'LOT-00003').querySelector('button')).toBeNull();
  });

  it('Démarrer passe le lot en cours sans recharger la liste', async () => {
    startLot.mockReturnValue(answer('IN_PROGRESS'));
    const element = await open('SELLER');

    button(row(element, 'LOT-00001'), 'Démarrer')?.click();
    await fixture.whenStable();

    expect(startLot).toHaveBeenCalledWith('lot-00001');
    expect(row(element, 'LOT-00001').textContent).toContain('En cours');
    expect(button(row(element, 'LOT-00001'), 'Démarrer')).toBeUndefined();
    expect(TestBed.inject(ToastService).toasts().at(-1)?.messageKey).toBe(
      'production.startedToast',
    );
  });

  it('Terminer un lot en cours le passe à Terminé et retire ses boutons', async () => {
    completeLot.mockReturnValue(answer('COMPLETED'));
    const element = await open('SELLER');

    button(row(element, 'LOT-00002'), 'Terminer')?.click();
    await fixture.whenStable();
    confirm(element);
    await fixture.whenStable();

    expect(completeLot).toHaveBeenCalledWith('lot-00002');
    expect(row(element, 'LOT-00002').textContent).toContain('Terminé');
    expect(row(element, 'LOT-00002').querySelector('button')).toBeNull();
    expect(cost).not.toHaveBeenCalled();
  });

  it('après un lot terminé, propose à l’administrateur le coût du lot pour la fiche (PRD-06)', async () => {
    completeLot.mockReturnValue(answer('COMPLETED'));
    cost.mockReturnValue(
      of({
        number: 'LOT-00002',
        articleName: 'Savon noir',
        status: 'VALIDATED',
        unitCost: 5000,
        articleCost: 4000,
        latest: true,
      } as LotCostRDto),
    );
    const element = await open('ADMIN');

    button(row(element, 'LOT-00002'), 'Terminer')?.click();
    await fixture.whenStable();
    confirm(element);
    await fixture.whenStable();

    expect(cost).toHaveBeenCalledWith('lot-00002');
    expect(element.querySelector('vvs-lot-cost-offer')?.textContent).toContain('Savon noir');
  });

  it('ouvre les lots plus anciens, page par page (SYS-15)', async () => {
    const element = await open('SELLER');
    expect(element.querySelector('.range')?.textContent).toContain('1–10 sur 25');

    element.querySelector<HTMLButtonElement>('button[aria-label="Page suivante"]')?.click();
    await fixture.whenStable();

    expect(lots.mock.lastCall?.[0]).toEqual({ page: 2, size: 10 });
  });

  it('Terminer demande d’abord une confirmation, et Annuler ne termine rien', async () => {
    const element = await open('SELLER');

    button(row(element, 'LOT-00002'), 'Terminer')?.click();
    await fixture.whenStable();
    const dialog = element.querySelector('vvs-confirm-dialog') as HTMLElement;
    expect(dialog.textContent).toContain('Terminer le lot LOT-00002 ?');
    button(dialog, 'Annuler')?.click();
    await fixture.whenStable();

    expect(completeLot).not.toHaveBeenCalled();
    expect(element.querySelector('vvs-confirm-dialog')).toBeNull();
  });

  it('garde le statut et affiche l’erreur quand le serveur refuse (stock insuffisant)', async () => {
    completeLot.mockReturnValue(throwError(() => new Error('Stock insuffisant')));
    const element = await open('ADMIN');

    button(row(element, 'LOT-00001'), 'Terminer')?.click();
    await fixture.whenStable();
    confirm(element);
    await fixture.whenStable();

    expect(row(element, 'LOT-00001').textContent).toContain('Planifié');
    expect(TestBed.inject(ToastService).toasts().at(-1)).toMatchObject({
      messageKey: 'production.statusError',
      tone: 'danger',
    });
  });

  it('hors ligne : la saisie part en file et le statut affiché ne change pas', async () => {
    startLot.mockReturnValue(of({ queued: true }));
    const element = await open('SELLER');

    button(row(element, 'LOT-00001'), 'Démarrer')?.click();
    await fixture.whenStable();

    expect(row(element, 'LOT-00001').textContent).toContain('Planifié');
    expect(TestBed.inject(ToastService).toasts().at(-1)?.messageKey).toBe('common.queuedSaved');
  });
});
