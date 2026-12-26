import { TestBed } from '@angular/core/testing';
import { ClosingCashLineRDto } from './closing-cash-models';
import { ClosingCashState, expectedCashOf, preparedCashOf } from './closing-cash-state';
import { TILL, TILL_PREPARED, cashOf } from './closing-testing';

describe('ClosingCashState', () => {
  let sut: ClosingCashState;

  const load = (line: Partial<ClosingCashLineRDto>): void =>
    sut.data.set({ ...cashOf(), locations: [{ ...TILL, expected: 1000.5, ...line }] });

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ClosingCashState] });
    sut = TestBed.inject(ClosingCashState);
  });

  it('should not be ready before the cash is read', () => {
    expect(sut.ready()).toBe(false);
  });

  it('should require a count only when cash is expected', () => {
    load({});
    expect(sut.missing()).toHaveLength(1);
    expect(sut.toRequest()).toBeNull();

    load({ expected: 0, required: false });
    expect(sut.missing()).toHaveLength(0);
    expect(sut.ready()).toBe(true);
  });

  it('should be ready only once the typed amount is the saved one', () => {
    load({});
    sut.setCounted('store-id', '1000,50');
    sut.setFloat('store-id', '1000,50');

    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.ready()).toBe(false);
    expect(sut.toRequest()).toEqual({
      counts: [{ locationId: 'store-id', counted: 1000.5, note: null }],
    });

    load({ counted: 1000.5, floatLeft: 1000.5, status: 'MATCHED' });
    expect(sut.ready()).toBe(true);
  });

  it('should keep the typed amounts when the expected cash is read again, not for another day', () => {
    load({});
    sut.setCounted('store-id', '900');

    load({ expected: 900 });
    expect(sut.rows()[0]).toMatchObject({ text: '900', gap: 0 });

    sut.data.update((data) => data && { ...data, businessDate: '2026-12-22' });
    expect(sut.rows()[0]).toMatchObject({ text: '' });
  });

  it('should ask again for a saved amount that was erased', () => {
    load({ expected: 0, counted: 500, floatLeft: 500, status: 'EXPLAINED' });

    sut.setCounted('store-id', '');

    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });

  it('should leave the explanation of a gap to the seller', () => {
    load({ counted: 900, floatLeft: 900, status: 'UNEXPLAINED' });
    sut.setFloat('store-id', '900');
    expect(sut.rows()[0].gap).toBe(-100.5);
    expect(sut.ready()).toBe(true);

    sut.setNote('store-id', ' Monnaie rendue en trop ');
    expect(sut.toRequest()?.counts[0].note).toBe('Monnaie rendue en trop');
  });

  it('should count the prepared cash with the rest (DEP-04)', () => {
    load({ ...TILL_PREPARED, prepared: 950 });
    sut.setCounted('store-id', '1000,5');
    expect(sut.rows()[0]).toMatchObject({ kept: 50.5, belowPrepared: false });

    sut.setCounted('store-id', '949');

    expect(sut.rows()[0].belowPrepared).toBe(true);
    expect(sut.hasInvalid()).toBe(true);
  });

  it('should wait for the kept float, then for the preparation of the rest (JR-14)', () => {
    const line = { counted: 1000.5, floatLeft: 1000.5, status: 'MATCHED' as const };
    load(line);
    expect(sut.floatMissing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);

    sut.setFloat('store-id', '50');
    expect(sut.floatMissing()).toHaveLength(0);
    expect(sut.unprepared()[0].toPrepare).toBe(950.5);
    expect(sut.ready()).toBe(false);

    sut.setFloat('store-id', '1000,5');
    expect(sut.ready()).toBe(true);
  });

  it('should keep the typed float when the count is saved, not for another day (JR-14)', () => {
    load({ suggestedFloat: 50 });
    sut.setCounted('store-id', '1000,5');
    sut.setFloat('store-id', '80');

    load({ suggestedFloat: 50, counted: 1000.5, floatLeft: 1000.5, status: 'MATCHED' });
    expect(sut.rows()[0]).toMatchObject({ floatText: '80', toPrepare: 920.5 });

    sut.data.update((data) => data && { ...data, businessDate: '2026-12-22' });
    expect(sut.rows()[0].floatText).toBe('50');
  });

  it('should know the cash left to take and the cash waiting for the owner (DEP-04)', () => {
    const cash = cashOf(TILL_PREPARED);

    expect(expectedCashOf(cash).get('store-id')).toBe(50000);
    expect([...preparedCashOf(cash)]).toEqual([['store-id', 436500]]);
  });

  it('should take the cash handed over off the typed count (JR-12)', () => {
    load({});
    sut.setCounted('store-id', '1000,5');

    load({ expected: 700.5, withdrawals: 300 });

    expect(sut.rows()[0]).toMatchObject({ text: '700.5', gap: 0 });
  });

  it('should keep a count made after the cash had left (JR-12)', () => {
    load({});
    sut.setCounted('store-id', '700,5');

    load({ expected: 700.5, withdrawals: 300 });

    expect(sut.rows()[0]).toMatchObject({ text: '700,5', gap: 0 });
  });

  it('should empty the counted cash once the till has moved', () => {
    load({ counted: 900, status: 'MOVED' });

    expect(sut.rows()[0]).toMatchObject({ text: '', unsaved: false });
    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });
});
