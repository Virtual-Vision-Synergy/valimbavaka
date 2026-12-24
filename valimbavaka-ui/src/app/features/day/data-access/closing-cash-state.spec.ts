import { TestBed } from '@angular/core/testing';
import { ClosingCashLineRDto } from './closing-cash-models';
import { ClosingCashState, toAmount } from './closing-cash-state';
import { TILL, cashOf } from './closing-testing';

describe('ClosingCashState', () => {
  let sut: ClosingCashState;

  const load = (line: Partial<ClosingCashLineRDto>): void =>
    sut.data.set({ ...cashOf(), locations: [{ ...TILL, expected: 1000.5, ...line }] });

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

    load({ expected: 0, required: false });
    expect(sut.missing()).toHaveLength(0);
    expect(sut.ready()).toBe(true);
  });

  it('should be ready only once the typed amount is the saved one', () => {
    load({});
    sut.setCounted('store-id', '1000,50');

    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.ready()).toBe(false);
    expect(sut.toRequest()).toEqual({
      counts: [{ locationId: 'store-id', counted: 1000.5, floatLeft: null, note: null }],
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
    expect(sut.rows()[0].gap).toBe(-100.5);
    expect(sut.ready()).toBe(true);

    sut.setNote('store-id', ' Monnaie rendue en trop ');
    expect(sut.toRequest()?.counts[0].note).toBe('Monnaie rendue en trop');
  });

  it('should keep a float and hand over the rest (JR-12)', () => {
    load({});
    sut.setCounted('store-id', '1000,5');
    expect(sut.rows()[0].toHandOver).toBe(0);

    sut.setFloat('store-id', '50');

    expect(sut.rows()[0]).toMatchObject({ toHandOver: 950.5, floatInvalid: false });
    expect(sut.toRequest()?.counts[0]).toMatchObject({ counted: 1000.5, floatLeft: 50 });
  });

  it('should refuse a float above the counted cash, or that is not an amount (JR-12)', () => {
    load({});
    sut.setCounted('store-id', '100');
    for (const text of ['100,01', 'abc', '-1']) {
      sut.setFloat('store-id', text);
      expect(sut.rows()[0]).toMatchObject({ floatInvalid: true, toHandOver: null });
      expect(sut.hasInvalid()).toBe(true);
    }
    sut.setFloat('store-id', '100');
    expect(sut.hasInvalid()).toBe(false);
  });

  it('should show the saved float again, and save it alone once changed (JR-12)', () => {
    load({ counted: 1000.5, floatLeft: 50, toHandOver: 950.5, status: 'MATCHED' });
    expect(sut.rows()[0]).toMatchObject({ floatText: '50', toHandOver: 950.5 });
    expect(sut.ready()).toBe(true);

    sut.setFloat('store-id', '60');

    expect(sut.ready()).toBe(false);
    expect(sut.toRequest()?.counts[0]).toMatchObject({ counted: 1000.5, floatLeft: 60 });
  });

  it('should take the cash handed over off the typed count (JR-12)', () => {
    load({});
    sut.setCounted('store-id', '1000,5');
    sut.setFloat('store-id', '50');

    load({ expected: 700.5, withdrawals: 300 });
    expect(sut.rows()[0]).toMatchObject({ text: '700.5', gap: 0, toHandOver: 650.5 });

    load({ expected: 50, withdrawals: 950.5 });
    expect(sut.rows()[0]).toMatchObject({ text: '50', gap: 0, toHandOver: 0, floatText: '' });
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
