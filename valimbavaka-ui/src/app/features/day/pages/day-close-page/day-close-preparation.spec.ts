import { TestBed } from '@angular/core/testing';
import { TILL_PREPARED, cashOf, closingOf } from '../../data-access/closing-testing';
import { CASH_URL, ClosingPageDriver } from './day-close-testing';

const PREPARE_URL = `${CASH_URL}/preparations?date=2026-11-11`;
const CANCEL_URL = `${CASH_URL}/preparations/store-id/cancellation?date=2026-11-11`;

/** Décaissement préparé à la clôture (DEP-04) : une seule somme, le fond de demain se calcule. */
describe('DayClosePage preparation', () => {
  let page: ClosingPageDriver;

  const openForm = async (): Promise<void> => {
    page.find('.cash-prepare').click();
    await page.settle();
  };
  const submit = (): void => {
    page.find('vvs-closing-preparation-form form').dispatchEvent(new Event('submit'));
    TestBed.tick();
  };

  beforeEach(() => (page = new ClosingPageDriver()));

  afterEach(() => page.httpMock.verify());

  it('should wait for a count before preparing anything', async () => {
    await page.open('SELLER');
    await page.answer();
    const button = page.find<HTMLButtonElement>('.cash-prepare');
    expect(button.disabled).toBe(true);

    page.type('#cash-counted', '486500');

    expect(button.disabled).toBe(false);
    expect(page.text('.cash-next-float dd')).toBe('486 500 Ar');
  });

  it('should propose to leave the morning float, then send the count and the amount together', async () => {
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf({ openingFloat: 50000 }));
    page.type('#cash-counted', '486500');

    await openForm();
    expect(page.find<HTMLInputElement>('#preparation-amount').value).toBe('436500');
    expect(page.text('vvs-closing-preparation-form .kept strong')).toBe('50 000 Ar');
    submit();

    const request = page.httpMock.expectOne(PREPARE_URL);
    expect(request.request.body).toEqual({
      count: { locationId: 'store-id', counted: 486500, note: null },
      amount: 436500,
    });
    request.flush(cashOf(TILL_PREPARED));
    await page.settle();
    expect(page.host.querySelector('vvs-closing-preparation-form')).toBeNull();
    expect(page.text('.cash-prepared')).toContain('DEC-0005');
    expect(page.text('.cash-prepared vvs-status-badge')).toBe('Préparé');
    expect(page.text('.cash-prepared dd')).toBe('−436 500 Ar');
    expect(page.text('.cash-next-float dd')).toBe('50 000 Ar');
  });

  it('should refuse more than the counted cash, or nothing', async () => {
    await page.open('SELLER');
    await page.answer();
    page.type('#cash-counted', '486500');
    await openForm();

    for (const [amount, message] of [
      ['486500,01', 'Au plus ce qui est compté'],
      ['0', 'supérieur à 0'],
      ['abc', 'supérieur à 0'],
    ]) {
      page.type('#preparation-amount', amount);
      submit();
      expect(page.text('#preparation-error')).toContain(message);
    }
  });

  it('should keep the form and say why the server refuses', async () => {
    await page.open('SELLER');
    await page.answer();
    page.type('#cash-counted', '486500');
    await openForm();
    submit();

    page.httpMock.expectOne(PREPARE_URL).flush(
      {
        status: 409,
        code: 'CONFLICT',
        detail: 'Un décaissement est déjà préparé pour cette caisse.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    await page.settle();

    expect(page.text('vvs-closing-preparation-form .alert')).toContain('déjà préparé');
  });

  it('should ask to count the prepared cash with the rest', async () => {
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf(TILL_PREPARED));

    page.type('#cash-counted', '50000');

    expect(page.text('#cash-error')).toContain('436 500 Ar');
    expect(page.saveButton.disabled).toBe(true);
  });

  it('should put the prepared cash back in the till', async () => {
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf(TILL_PREPARED));

    page.find('.cash-cancel-preparation').click();
    await page.reread(
      CANCEL_URL,
      cashOf({ ...TILL_PREPARED, prepared: 0, preparation: null, floatLeft: 486500 }),
    );

    expect(page.host.querySelector('.cash-prepared')).toBeNull();
    expect(page.text('.cash-next-float dd')).toBe('486 500 Ar');
  });

  it('should only show the preparation once the cash is received or the day locked', async () => {
    const preparation = { ...TILL_PREPARED.preparation!, status: 'VALIDATED' as const };
    await page.open('SELLER');
    await page.answer(closingOf(), cashOf({ ...TILL_PREPARED, preparation }));

    expect(page.text('.cash-prepared vvs-status-badge')).toBe('Effectué');
    expect(page.host.querySelector('.cash-cancel-preparation')).toBeNull();
  });

  it('should show the cash put back in the till on its own line', async () => {
    await page.open('ADMIN');
    await page.answer(closingOf(), cashOf({ withdrawals: -5000, returned: 7000 }));

    expect(page.text('.cash-withdrawals dd')).toBe('−2 000 Ar');
    expect(page.text('.cash-returned dd')).toBe('+7 000 Ar');
  });
});
