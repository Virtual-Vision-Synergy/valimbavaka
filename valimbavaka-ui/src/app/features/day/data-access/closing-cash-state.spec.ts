import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { ClosingCashLineRDto } from './closing-cash-models';
import { ClosingCashState, toAmount } from './closing-cash-state';
import { TILL, cashOf } from './closing-testing';

describe('ClosingCashState', () => {
  let sut: ClosingCashState;

  const load = (line: Partial<ClosingCashLineRDto>): void =>
    sut.data.set({ ...cashOf(), locations: [{ ...TILL, expected: 1000.5, ...line }] });
  const start = (role: 'ADMIN' | 'SELLER'): void => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [ClosingCashState] });
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    sut = TestBed.inject(ClosingCashState);
  };

  beforeEach(() => start('ADMIN'));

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
    sut.setFloatLeft('store-id', '100');

    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.ready()).toBe(false);
    expect(sut.rows()[0].withdrawn).toBe(900.5);
    expect(sut.toRequest()).toEqual({
      counts: [{ locationId: 'store-id', counted: 1000.5, floatLeft: 100, note: null }],
    });

    load({ counted: 1000.5, floatLeft: 100, status: 'MATCHED' });
    expect(sut.ready()).toBe(true);
  });

  it('should ask how much stays in the till, unless nothing is counted', () => {
    load({ counted: 500, status: 'EXPLAINED' });
    expect(sut.floatMissing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);

    load({ expected: 0, counted: 0, status: 'MATCHED' });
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
    load({ expected: 0, counted: 500, status: 'EXPLAINED' });

    sut.setCounted('store-id', '');

    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });

  it('should ask a seller to explain a gap, once she sees it', () => {
    start('SELLER');
    load({ expected: null });
    sut.setCounted('store-id', '900');
    sut.setFloatLeft('store-id', '0');
    expect(sut.noteMissing()).toHaveLength(0);

    load({ counted: 900, floatLeft: 0, status: 'UNEXPLAINED' });
    expect(sut.rows()[0]).toMatchObject({ gap: -100.5, noteMissing: true });
    expect(sut.pending()).toEqual({ part: 'Note', locations: 'Boutique' });
    expect(sut.ready()).toBe(false);

    sut.setNote('store-id', ' Monnaie rendue en trop ');
    expect(sut.toRequest()?.counts[0].note).toBe('Monnaie rendue en trop');
  });

  it.each(['RECOUNT', 'MOVED'] as const)('should empty the counted cash to %s', (status) => {
    start('SELLER');

    load({ expected: null, counted: 900, floatLeft: 50, status });

    expect(sut.rows()[0]).toMatchObject({ text: '', floatText: '50', unsaved: false });
    expect(sut.missing()).toHaveLength(1);
    expect(sut.ready()).toBe(false);
  });
});
