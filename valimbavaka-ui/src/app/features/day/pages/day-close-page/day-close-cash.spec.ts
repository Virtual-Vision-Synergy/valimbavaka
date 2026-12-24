import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { ApiError } from '../../../../core/http/problem-detail';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { ClosingCashLineRDto, ClosingCashRDto } from '../../data-access/closing-cash-models';
import { DayClosingRDto } from '../../data-access/day-models';
import { DayClosePage } from './day-close-page';

const URL = '/api/v1/days/closing';
const CASH_URL = '/api/v1/days/closing/cash';
const CHECKLIST_URL = '/api/v1/days/closing/checklist';

const CLOSING: DayClosingRDto = {
  businessDayId: 'day-id',
  businessDate: '2026-11-11',
  status: 'OPEN',
  locations: [
    {
      locationId: 'store-id',
      code: 'STORE',
      label: 'Boutique',
      lines: [
        {
          articleId: 'soap',
          reference: 'ART-0031',
          name: 'Savon noir',
          opening: 4,
          received: 0,
          transferred: 30,
          returned: 1,
          sold: 19,
          delivered: 0,
          salon: 0,
          shooting: 2,
          theoretical: 14,
          systemStock: 12,
          gap: -2,
          counted: null,
          reason: null,
        },
        {
          articleId: 'oil',
          reference: 'ART-0087',
          name: 'Huile de coco',
          opening: 0,
          received: 0,
          transferred: 10,
          returned: 0,
          sold: 4,
          delivered: 0,
          salon: 0,
          shooting: 0,
          theoretical: 6,
          systemStock: 6,
          gap: 0,
          counted: null,
          reason: null,
        },
      ],
    },
    {
      locationId: 'delivery-id',
      code: 'DELIVERY',
      label: 'Livraison',
      lines: [],
    },
    { locationId: 'salon-id', code: 'TRADE_SHOW', label: 'Salon', lines: [] },
  ],
};

function till(code: string, label: string, expected: number): ClosingCashLineRDto {
  const id = { STORE: 'store-id', DELIVERY: 'delivery-id', TRADE_SHOW: 'salon-id' }[code] ?? code;
  return {
    locationId: id,
    code,
    label,
    expected,
    otherMethods: 7000,
    cashExpenses: 0,
    openingFloat: 0,
    counted: null,
    floatLeft: null,
    gap: null,
    countedAt: null,
  };
}

/** Caisse non comptée : 486 500 Ar attendus à la boutique, rien ailleurs. */
const CASH: ClosingCashRDto = {
  businessDate: '2026-11-11',
  status: 'OPEN',
  locations: [
    till('STORE', 'Boutique', 486500),
    till('DELIVERY', 'Livraison', 0),
    till('TRADE_SHOW', 'Salon', 0),
  ],
  servicesCount: 2,
  servicesTotal: 60000,
  salesTotal: 640000,
  expensesTotal: 25000,
  netTotal: 615000,
};

const CASH_SAVED: ClosingCashRDto = {
  ...CASH,
  locations: [
    {
      ...CASH.locations[0],
      counted: 485000,
      floatLeft: 50000,
      gap: -1500,
      countedAt: '2026-11-11T15:00:00Z',
    },
    ...CASH.locations.slice(1),
  ],
};

/** Caisse du soir et liste de contrôle (JR-06) : valeurs du serveur, jamais préremplies avec l'attendu. */
describe('DayClosePage cash', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<DayClosePage>;
  const submit = vi.fn();

  const open = async (): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [DayClosePage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
        { provide: OutboxService, useValue: { submit } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DayClosePage);
    fixture.detectChanges();
  };

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;

  const answer = async (body: DayClosingRDto): Promise<void> => {
    httpMock.expectOne(URL).flush(body);
    httpMock.expectOne(CASH_URL).flush(CASH);
    httpMock
      .expectOne(CHECKLIST_URL)
      .flush({ deliveriesDone: 12, deliveriesTotal: 14, lateShootings: 2 });
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const saveButton = (): HTMLButtonElement =>
    Array.from(host().querySelectorAll<HTMLButtonElement>('.count button'))[0];

  const chooseReason = (key: string, reason: string): void => {
    const select = host().querySelector<HTMLSelectElement>(`[id="reason-${key}"]`)!;
    select.value = reason;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  };

  const cashInput = (selector = '#cash-counted'): HTMLInputElement =>
    host().querySelector<HTMLInputElement>(selector)!;

  const typeCash = (text: string, selector?: string): void => {
    cashInput(selector).value = text;
    cashInput(selector).dispatchEvent(new Event('input'));
    fixture.detectChanges();
  };

  const textOf = (selector: string): string =>
    (host().querySelector(selector)?.textContent ?? '').replace(/\s+/g, ' ').trim();

  beforeEach(() => submit.mockReset());

  afterEach(() => httpMock.verify());

  it('should leave the counted cash empty, without gap, until the administrator types it', async () => {
    await open();
    await answer(CLOSING);

    expect(textOf('.cash-expected')).toBe('486 500 Ar');
    expect(cashInput().value).toBe('');
    expect(textOf('.cash-gap')).toBe('—');
    expect(textOf('.services')).toContain('moyen de paiement non saisi');
    expect(textOf('.services')).toContain('60 000 Ar');

    typeCash('485 000');

    expect(textOf('.cash-gap')).toBe('−1 500 Ar');
  });

  it('should take the expenses of the day off its sales', async () => {
    await open();
    await answer(CLOSING);

    expect(textOf('.day-sales dd')).toBe('640 000 Ar');
    expect(textOf('.day-expenses dd')).toBe('−25 000 Ar');
    expect(textOf('.day-net dd')).toBe('615 000 Ar');
  });

  it('should ask for the float left for the next day once the cash is counted', async () => {
    await open();
    await answer(CLOSING);
    chooseReason('SHOP:soap', 'LOSS');

    typeCash('485000');
    expect(textOf('#count-hint')).toContain('fond laissé en caisse : Boutique');

    typeCash('485001', '#cash-float');
    expect(textOf('#cash-error')).toContain('au plus égal');
    expect(saveButton().disabled).toBe(true);
  });

  it('should record an expense from the closing and keep the typed cash', async () => {
    await open();
    await answer(CLOSING);
    submit.mockReturnValue(of({ queued: false, body: {} }));
    typeCash('470000');

    host().querySelector<HTMLButtonElement>('.cash-spend')?.click();
    fixture.detectChanges();
    typeCash('15000', '#expense-amount');
    typeCash('Déjeuner', '#expense-reason');
    host().querySelector('vvs-expense-form form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    const line = { ...CASH.locations[0], expected: 471500, cashExpenses: 15000 };
    httpMock.expectOne(CASH_URL).flush({ ...CASH, locations: [line, ...CASH.locations.slice(1)] });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(submit).toHaveBeenCalledWith(
      'POST',
      '/api/v1/expenses',
      expect.objectContaining({ amount: 15000, stockLocationId: 'store-id', reason: 'Déjeuner' }),
    );
    expect(host().querySelector('vvs-expense-form')).toBeNull();
    expect(cashInput().value).toBe('470000');
    expect(textOf('.cash-gap')).toBe('−1 500 Ar');
  });

  it('should refuse to save an unreadable cash amount', async () => {
    await open();
    await answer(CLOSING);
    chooseReason('SHOP:soap', 'LOSS');

    typeCash('12,345');

    expect(cashInput().getAttribute('aria-invalid')).toBe('true');
    expect(textOf('#cash-error')).toContain('2 décimales');
    expect(saveButton().disabled).toBe(true);
  });

  it('should save the stock and the cash with the same button', async () => {
    await open();
    await answer(CLOSING);
    submit.mockImplementation((_method: string, url: string) =>
      of({ queued: false, body: url === CASH_URL ? CASH_SAVED : CLOSING }),
    );
    chooseReason('SHOP:soap', 'LOSS');
    typeCash('485000');
    typeCash('50 000', '#cash-float');
    expect(textOf('.cash-withdrawn')).toContain('435 000 Ar');

    saveButton().click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(submit).toHaveBeenCalledTimes(2);
    expect(submit).toHaveBeenLastCalledWith('PUT', CASH_URL, {
      counts: [{ locationId: 'store-id', counted: 485000, floatLeft: 50000 }],
    });
    expect(cashInput().value).toBe('485000');
    expect(host().querySelector('.count [role="alert"]')).toBeNull();
  });

  it('should say that only the stock is saved when the cash is refused, and keep the typed cash', async () => {
    await open();
    await answer(CLOSING);
    submit.mockImplementation((_method: string, url: string) =>
      url === CASH_URL
        ? throwError(() => new ApiError(409, 'CONFLICT', 'La journée est déjà clôturée.'))
        : of({ queued: false, body: CLOSING }),
    );
    chooseReason('SHOP:soap', 'LOSS');
    typeCash('485000');

    saveButton().click();
    await fixture.whenStable();
    fixture.detectChanges();

    const report = textOf('.count [role="alert"]');
    expect(report).toContain('Stock : enregistré.');
    expect(report).toContain('Caisse non enregistrée : La journée est déjà clôturée.');
    expect(cashInput().value).toBe('485000');
  });

  it('should still save the cash and say that the stock is refused', async () => {
    await open();
    await answer(CLOSING);
    submit.mockImplementation((_method: string, url: string) =>
      url === CASH_URL
        ? of({ queued: false, body: CASH_SAVED })
        : throwError(() => new ApiError(422, 'VALIDATION_FAILED', 'Un motif est obligatoire.')),
    );
    chooseReason('SHOP:soap', 'LOSS');
    typeCash('485000');

    saveButton().click();
    await fixture.whenStable();
    fixture.detectChanges();

    const report = textOf('.count [role="alert"]');
    expect(report).toContain('Stock non enregistré : Un motif est obligatoire.');
    expect(report).toContain('Caisse : enregistrée.');
  });

  it('should show the checklist of the server and lead to the shootings, without a false return', async () => {
    await open();
    await answer(CLOSING);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    expect(textOf('.checks')).toContain('12 / 14');
    const link = Array.from(host().querySelectorAll<HTMLButtonElement>('.checks button')).find(
      (button) => button.textContent?.includes('2 en retard'),
    );
    link?.click();

    expect(navigate).toHaveBeenCalledWith(['/services'], { queryParams: { view: 'shooting' } });
    expect(textOf('.checks')).toContain('2 en retard');
  });
});
