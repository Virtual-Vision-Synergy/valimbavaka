import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import axe from 'axe-core';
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
const COUNTS_URL = '/api/v1/days/closing/counts';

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
  salesTotal: 0,
  expensesTotal: 0,
  netTotal: 0,
};

/** Réconciliation de clôture (JR-04) : les six composantes, le théorique, le compté et l'écart. */
describe('DayClosePage', () => {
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

  const cells = (row: number): string[] =>
    Array.from(host().querySelectorAll('tbody tr')[row].querySelectorAll('td')).map((cell) => {
      const input = cell.querySelector('input');
      return (input ? input.value : (cell.textContent ?? '')).replace(/\s+/g, ' ').trim();
    });

  const saveButton = (): HTMLButtonElement =>
    Array.from(host().querySelectorAll<HTMLButtonElement>('.count button'))[0];

  const chooseReason = (key: string, reason: string): void => {
    const select = host().querySelector<HTMLSelectElement>(`[id="reason-${key}"]`)!;
    select.value = reason;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  };

  beforeEach(() => submit.mockReset());

  afterEach(() => httpMock.verify());

  it('should show the six components, the theoretical, the count and the gap of each article', async () => {
    await open();

    await answer(CLOSING);

    const headers = Array.from(host().querySelectorAll('thead th')).map((th) =>
      (th.textContent ?? '').trim(),
    );
    expect(headers).toEqual(
      expect.arrayContaining([
        'Transféré',
        'Retour',
        'Vendu',
        'Livré',
        'Salon',
        'Shooting',
        'Théorique',
        'Compté',
        'Écart',
      ]),
    );
    // report, transféré, retour, vendu, livré, salon, shooting, théorique, compté, écart
    expect(cells(0).slice(0, 10)).toEqual(['4', '30', '1', '19', '0', '0', '2', '14', '12', '−2']);
    expect(cells(1).slice(0, 10)).toEqual(['0', '10', '0', '4', '0', '0', '0', '6', '6', '0']);
  });

  it('should compute the gap again when the administrator changes the count', async () => {
    await open();
    await answer(CLOSING);
    const input = host().querySelectorAll('tbody tr')[1].querySelector('input')!;

    input.value = '5';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(cells(1).slice(7, 10)).toEqual(['6', '5', '−1']);
  });

  it('should keep the count disabled while a gap has no reason', async () => {
    await open();
    await answer(CLOSING);

    expect(saveButton().disabled).toBe(true);
    expect(host().querySelector('.count .hint')?.textContent).toContain('1 écart sans motif');
    saveButton().click();
    expect(submit).not.toHaveBeenCalled();
  });

  it('should save every count with the reason of each gap once all gaps are explained', async () => {
    await open();
    await answer(CLOSING);
    submit.mockReturnValue(of({ queued: true }));

    chooseReason('SHOP:soap', 'BREAKAGE');
    expect(saveButton().disabled).toBe(false);
    saveButton().click();

    expect(submit).toHaveBeenCalledWith('PUT', COUNTS_URL, {
      counts: [
        { locationId: 'store-id', articleId: 'soap', counted: 12, reason: 'BREAKAGE' },
        { locationId: 'store-id', articleId: 'oil', counted: 6, reason: null },
      ],
    });
  });

  it('should not send the reason of a line whose count matches the theoretical', async () => {
    await open();
    await answer(CLOSING);
    submit.mockReturnValue(of({ queued: true }));
    chooseReason('SHOP:soap', 'LOSS');
    const input = host().querySelectorAll('tbody tr')[0].querySelector('input')!;
    input.value = '14';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    saveButton().click();

    const request = submit.mock.calls[0][2] as { counts: { reason: string | null }[] };
    expect(request.counts[0].reason).toBeNull();
  });

  it('should show the refusal of the server when a gap has no reason (422)', async () => {
    await open();
    await answer(CLOSING);
    submit.mockReturnValue(
      throwError(
        () =>
          new ApiError(
            422,
            'VALIDATION_FAILED',
            'Un motif est obligatoire pour chaque écart : ART-0031.',
          ),
      ),
    );
    chooseReason('SHOP:soap', 'LOSS');

    saveButton().click();
    fixture.detectChanges();

    expect(host().querySelector('.count [role="alert"]')?.textContent).toContain(
      'Un motif est obligatoire',
    );
  });

  it('should show the saved count and reason returned by the server', async () => {
    await open();
    await answer(CLOSING);
    const stored = { ...CLOSING.locations[0].lines[0], counted: 12, reason: 'BREAKAGE' as const };
    const saved: DayClosingRDto = {
      ...CLOSING,
      locations: [
        { ...CLOSING.locations[0], lines: [stored, CLOSING.locations[0].lines[1]] },
        ...CLOSING.locations.slice(1),
      ],
    };
    submit.mockReturnValue(of({ queued: false, body: saved }));
    chooseReason('SHOP:soap', 'BREAKAGE');

    saveButton().click();
    await fixture.whenStable();
    fixture.detectChanges();

    const select = host().querySelector<HTMLSelectElement>('[id="reason-SHOP:soap"]')!;
    expect(select.value).toBe('BREAKAGE');
    expect(host().querySelectorAll('tbody tr')).toHaveLength(2);
  });

  it('should list the three locations of the closing', async () => {
    await open();

    await answer(CLOSING);

    const chips = (host().textContent ?? '').replace(/\s+/g, ' ');
    expect(chips).toContain('Boutique');
    expect(chips).toContain('Livraison');
    expect(chips).toContain('Salon');
  });

  it('should tell the administrator that the day is not opened (409)', async () => {
    await open();

    httpMock
      .expectOne(URL)
      .flush(
        { code: 'CONFLICT', detail: "La journée du 11/11/2026 n'est pas ouverte." },
        { status: 409, statusText: 'Conflict' },
      );
    httpMock.expectOne(CASH_URL).flush({}, { status: 409, statusText: 'Conflict' });
    httpMock
      .expectOne(CHECKLIST_URL)
      .flush({ deliveriesDone: 0, deliveriesTotal: 0, lateShootings: 0 });
    await fixture.whenStable();
    fixture.detectChanges();

    const alert = host().querySelector('[role="alert"]');
    expect(alert?.textContent).toContain("n'est pas ouverte");
    expect(host().querySelector('table')).toBeNull();
  });

  it('should have no detectable accessibility violation', async () => {
    await open();
    await answer(CLOSING);
    document.body.appendChild(host());

    const results = await axe.run(host(), {
      runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
      rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
    });

    expect(
      results.violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`),
    ).toEqual([]);
    host().remove();
  });
});
