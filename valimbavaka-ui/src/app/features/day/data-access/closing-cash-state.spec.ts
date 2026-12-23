import { TestBed } from '@angular/core/testing';
import { ClosingCashLineRDto } from './closing-cash-models';
import { ClosingCashState, toAmount } from './closing-cash-state';

const STORE: ClosingCashLineRDto = {
  locationId: 'store-id',
  code: 'STORE',
  label: 'Boutique',
  expected: 1000.5,
  otherMethods: 0,
  cashExpenses: 0,
  openingFloat: 0,
  counted: null,
  floatLeft: null,
  gap: null,
  countedAt: null,
};

describe('ClosingCashState', () => {
  let sut: ClosingCashState;

  const load = (line: Partial<ClosingCashLineRDto>): void =>
    sut.data.set({
      businessDate: '2026-12-21',
      status: 'OPEN',
      locations: [{ ...STORE, ...line }],
      servicesCount: 0,
      servicesTotal: 0,
      salesTotal: 0,
      expensesTotal: 0,
      netTotal: 0,
    });

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ClosingCashState] });
    sut = TestBed.inject(ClosingCashState);
  });

  it('should read spaces and a decimal comma, and refuse anything else', () => {
    expect(toAmount('485 000')).toBe(485000);
    expect(toAmount('1200,5')).toBe(1200.5);
    expect(toAmount('0')).toBe(0);
    for (const text of ['', '-1', '1,234', 'abc', '12345678901234']) {
      expect(toAmount(text)).toBeNull();
    }
  });

  it('should not be ready before the cash is read', () => {
    expect(sut.ready()).toBe(false);
  });

  it('should require a count only when cash is expected', () => {
    load({});
    expect(sut.missing()).toHaveLength(1);
    expect(sut.toRequest()).toBeNull();

    load({ expected: 0 });
    expect(sut.missing()).toHaveLength(0);
    expect(sut.ready()).toBe(true);
  });

  it('should be ready only once the typed amount is the saved one', () => {
    load({});
    sut.setCounted('store-id', '1000,50');
    sut.setFloatLeft('store-id', '100');

    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.ready()).toBe(false);
    expect(sut.rows()[0].withdrawn).toBe(900.5);
    expect(sut.toRequest()).toEqual({
      counts: [{ locationId: 'store-id', counted: 1000.5, floatLeft: 100 }],
    });

    load({ counted: 1000.5, floatLeft: 100 });
    expect(sut.ready()).toBe(true);
  });

  it('should ask how much stays in the till, unless nothing is counted', () => {
    load({ counted: 500 });
    expect(sut.floatMissing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);

    load({ expected: 0, counted: 0 });
    expect(sut.floatMissing()).toHaveLength(0);
    expect(sut.ready()).toBe(true);
  });

  it('should refuse a float that is unreadable or above the counted cash', () => {
    load({});
    sut.setCounted('store-id', '500');

    for (const text of ['500,01', 'abc', '-1']) {
      sut.setFloatLeft('store-id', text);
      expect(sut.hasInvalid()).toBe(true);
    }
    sut.setFloatLeft('store-id', '500');
    expect(sut.hasInvalid()).toBe(false);
  });

  it('should keep the typed amounts when the expected cash is read again, not for another day', () => {
    load({});
    sut.setCounted('store-id', '900');
    sut.setFloatLeft('store-id', '50');

    load({ expected: 900 });
    expect(sut.rows()[0]).toMatchObject({ text: '900', floatText: '50', gap: 0 });

    sut.data.update((data) => data && { ...data, businessDate: '2026-12-22' });
    expect(sut.rows()[0]).toMatchObject({ text: '', floatText: '' });
  });

  it('should ask again for a saved amount that was erased', () => {
    load({ expected: 0, counted: 500 });

    sut.setCounted('store-id', '');

    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });
});
