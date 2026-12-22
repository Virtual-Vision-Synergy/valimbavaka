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
  counted: null,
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

    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.ready()).toBe(false);
    expect(sut.toRequest()).toEqual({ counts: [{ locationId: 'store-id', counted: 1000.5 }] });

    load({ counted: 1000.5 });
    expect(sut.ready()).toBe(true);
  });

  it('should ask again for a saved amount that was erased', () => {
    load({ expected: 0, counted: 500 });

    sut.setCounted('store-id', '');

    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });
});
