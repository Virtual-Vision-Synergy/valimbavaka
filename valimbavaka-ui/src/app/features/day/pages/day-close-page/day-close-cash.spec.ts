import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ApiError } from '../../../../core/http/problem-detail';
import {
  SAVED_LINES,
  SOAP,
  TILL_SAVED,
  cashOf,
  closingOf,
} from '../../data-access/closing-testing';
import { CASH_URL, ClosingPageDriver, SAVE_CASH_URL, countField, saved } from './day-close-testing';

/** Caisse du soir et liste de contrôle (JR-06) : valeurs du serveur, jamais préremplies avec l'attendu. */
describe('DayClosePage cash', () => {
  let page: ClosingPageDriver;

  const counted = (): string => page.find<HTMLInputElement>('#cash-counted').value;

  beforeEach(() => (page = new ClosingPageDriver()));

  afterEach(() => page.httpMock.verify());

  it('should leave the counted cash empty, without gap, until the administrator types it', async () => {
    await page.open();
    await page.answer();

    expect(page.text('.cash-expected')).toBe('486 500 Ar');
    expect(counted()).toBe('');
    expect(page.text('.cash-gap')).toBe('—');
    expect(page.text('.services')).toContain('en plus des ventes');
    expect(page.text('.services')).toContain('60 000 Ar');

    page.type('#cash-counted', '485 000');

    expect(page.text('.cash-gap')).toBe('−1 500 Ar');
  });

  it('should show the expected cash and the sales of the day to a seller', async () => {
    await page.open('SELLER');
    await page.answer();

    page.type('#cash-counted', '485000');

    expect(page.text('.cash-expected')).toBe('486 500 Ar');
    expect(page.text('.cash-gap')).toBe('−1 500 Ar');
    expect(page.text('.day-sales dd')).toBe('640 000 Ar');
  });

  it('should ask to count the cash again once the till has moved', async () => {
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf({ status: 'MOVED', counted: 485000 }));

    expect(page.text('.cash-recount')).toContain('recomptez les espèces');
    expect(counted()).toBe('');
  });

  it('should save the explanation of a cash gap', async () => {
    await page.open('SELLER');
    const line = {
      status: 'UNEXPLAINED' as const,
      counted: 485000,
      floatLeft: 485000,
      gap: -1500,
    };
    await page.answer(closingOf([]), cashOf(line));
    page.submit.mockReturnValue(of({ queued: true }));

    page.type('#cash-note', 'Monnaie rendue en trop');
    await page.save();

    expect(page.submit).toHaveBeenCalledWith('PUT', SAVE_CASH_URL, {
      counts: [
        {
          locationId: 'store-id',
          counted: 485000,
          floatLeft: null,
          note: 'Monnaie rendue en trop',
        },
      ],
    });
  });

  it('should take the expenses of the day off its sales', async () => {
    await page.open();
    await page.answer();

    expect(page.text('.day-sales dd')).toBe('640 000 Ar');
    expect(page.text('.day-expenses dd')).toBe('−25 000 Ar');
    expect(page.text('.day-net dd')).toBe('615 000 Ar');
  });

  it('should keep the counted cash in the till for the next day', async () => {
    await page.open('SELLER');
    await page.answer();
    expect(page.text('.cash-hand-over dd')).toBe('—');

    page.type('#cash-counted', '486500');

    expect(page.find<HTMLInputElement>('#cash-float').placeholder).toBe('486500');
    expect(page.text('.cash-hand-over dd')).toBe('0 Ar');
  });

  it('should say what is to hand over once a float is kept (JR-12)', async () => {
    await page.open('SELLER');
    await page.answer();

    page.type('#cash-counted', '486500');
    page.type('#cash-float', '50000');
    expect(page.text('.cash-hand-over')).toContain('À remettre au chef');
    expect(page.text('.cash-hand-over dd')).toBe('436 500 Ar');

    page.type('#cash-float', '500000');
    expect(page.text('#float-error')).toContain('au plus égal aux espèces comptées');
  });

  it('should show how the expected cash is made (JR-12)', async () => {
    await page.open('SELLER');
    const till = {
      openingFloat: 350000,
      carriedOver: 300000,
      cashReceived: 486500,
      withdrawals: 300000,
      expected: 536500,
    };
    await page.answer(closingOf(), cashOf(till));

    expect(page.text('.cash-opening dd')).toBe('50 000 Ar');
    expect(page.text('.cash-carried dd')).toBe('300 000 Ar');
    expect(page.text('.cash-received dd')).toBe('486 500 Ar');
    expect(page.text('.cash-withdrawals dd')).toBe('−300 000 Ar');
    expect(page.text('.cash-expected')).toBe('536 500 Ar');
  });

  it('should offer to record what is to hand over, then settle every amount (JR-12)', async () => {
    await page.open('ADMIN');
    await page.answer();
    page.submit.mockReturnValue(saved({}));
    page.type('#cash-counted', '486500');
    page.type('#cash-float', '50000');

    page.find('.cash-withdraw').click();
    await page.settle();
    expect(page.find<HTMLInputElement>('#withdrawal-amount').value).toBe('436500');
    page.find('vvs-withdrawal-form form').dispatchEvent(new Event('submit'));
    await page.reread(CASH_URL, cashOf({ expected: 50000, withdrawals: 436500 }));

    expect(counted()).toBe('50000');
    expect(page.text('.cash-gap')).toBe('0 Ar');
    expect(page.text('.cash-hand-over dd')).toBe('0 Ar');
  });

  it('should record an expense from the closing and keep the typed cash', async () => {
    await page.open();
    await page.answer();
    page.submit.mockReturnValue(saved({}));
    page.type('#cash-counted', '470000');

    page.find('.cash-spend').click();
    await page.settle();
    page.type('#expense-amount', '15000');
    page.type('#expense-reason', 'Déjeuner');
    page.find('vvs-expense-form form').dispatchEvent(new Event('submit'));
    await page.reread(CASH_URL, cashOf({ expected: 471500, cashExpenses: 15000 }));

    expect(page.submit).toHaveBeenCalledWith(
      'POST',
      '/api/v1/expenses',
      expect.objectContaining({ amount: 15000, stockLocationId: 'store-id', reason: 'Déjeuner' }),
    );
    expect(page.host.querySelector('vvs-expense-form')).toBeNull();
    expect(counted()).toBe('470000');
    expect(page.text('.cash-gap')).toBe('−1 500 Ar');
  });

  it('should record the takings handed to the owner from the closing', async () => {
    await page.open('ADMIN');
    await page.answer();
    page.submit.mockReturnValue(saved({}));

    page.find('.cash-withdraw').click();
    await page.settle();
    page.find('.take-all').click();
    page.find('vvs-withdrawal-form form').dispatchEvent(new Event('submit'));
    await page.reread(CASH_URL, cashOf({ expected: 0, withdrawals: 486500, required: false }));

    expect(page.submit).toHaveBeenCalledWith('POST', '/api/v1/withdrawals', {
      amount: 486500,
      stockLocationId: 'store-id',
      beneficiary: 'Le chef',
      reason: null,
    });
    expect(page.host.querySelector('vvs-withdrawal-form')).toBeNull();
    expect(page.text('.cash-withdrawals dd')).toBe('−486 500 Ar');
  });

  it('should show a seller the cash handed over during the day, without letting her record it (DEP-03)', async () => {
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf({ withdrawals: 300000 }));

    expect(page.text('.cash-withdrawals dd')).toBe('−300 000 Ar');
    expect(page.host.querySelector('.cash-withdraw')).toBeNull();
    expect(page.text('.cash-hint')).toContain('un administrateur');
    expect(page.host.querySelector('.cash-expenses')).toBeNull();
  });

  it('should refuse to save an unreadable cash amount', async () => {
    await page.open();
    await page.answer();

    page.type('#cash-counted', '12,345');

    expect(page.find('#cash-counted').getAttribute('aria-invalid')).toBe('true');
    expect(page.text('#cash-error')).toContain('2 décimales');
    expect(page.saveButton.disabled).toBe(true);
  });

  it('should save the stock and the cash with the same button', async () => {
    await page.open();
    await page.answer();
    page.answerSaves(saved(closingOf()), saved(cashOf(TILL_SAVED)));
    page.type(countField('soap'), '14');
    page.type('#cash-counted', '485000');

    await page.save();

    expect(page.submit).toHaveBeenCalledTimes(2);
    expect(page.submit).toHaveBeenLastCalledWith('PUT', SAVE_CASH_URL, {
      counts: [{ locationId: 'store-id', counted: 485000, floatLeft: null, note: null }],
    });
    expect(counted()).toBe('485000');
    expect(page.host.querySelector('.count [role="alert"]')).toBeNull();
  });

  it('should send only the cash when no article changed since the last save', async () => {
    await page.open();
    await page.answer(closingOf(SAVED_LINES));
    page.submit.mockReturnValue(saved(cashOf(TILL_SAVED)));

    page.type('#cash-counted', '485000');
    await page.save();

    expect(page.submit).toHaveBeenCalledTimes(1);
    expect(page.submit.mock.calls[0][1]).toBe(SAVE_CASH_URL);
  });

  it('should say that only the stock is saved when the cash is refused, and keep the typed cash', async () => {
    await page.open();
    await page.answer(closingOf([SOAP]));
    const refusal = new ApiError(409, 'CONFLICT', 'La journée est déjà clôturée.');
    page.answerSaves(
      saved(closingOf([{ ...SOAP, status: 'MATCHED', counted: 14 }])),
      throwError(() => refusal),
    );
    page.type(countField('soap'), '14');
    page.type('#cash-counted', '485000');

    await page.save();

    const report = page.text('.count [role="alert"]');
    expect(report).toContain('Stock : enregistré.');
    expect(report).toContain('Caisse non enregistrée : La journée est déjà clôturée.');
    expect(counted()).toBe('485000');
  });

  it('should still save the cash and say that the stock is refused', async () => {
    await page.open();
    await page.answer();
    const refusal = new ApiError(422, 'VALIDATION_FAILED', 'Quantité refusée.');
    page.answerSaves(
      throwError(() => refusal),
      saved(cashOf(TILL_SAVED)),
    );
    page.type(countField('soap'), '14');
    page.type('#cash-counted', '485000');

    await page.save();

    const report = page.text('.count [role="alert"]');
    expect(report).toContain('Stock non enregistré : Quantité refusée.');
    expect(report).toContain('Caisse : enregistrée.');
  });

  it('should show the checklist of the server and lead to the shootings, without a false return', async () => {
    await page.open();
    await page.answer();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    expect(page.text('.checks')).toContain('12 / 14');
    Array.from(page.host.querySelectorAll<HTMLButtonElement>('.checks button'))
      .find((button) => button.textContent?.includes('2 en retard'))
      ?.click();

    expect(navigate).toHaveBeenCalledWith(['/services'], { queryParams: { view: 'shooting' } });
    expect(page.text('.checks')).toContain('2 en retard');
  });
});
