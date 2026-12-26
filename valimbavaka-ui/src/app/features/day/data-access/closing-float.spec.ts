import { floatOf, toAmount } from './closing-float';
import { TILL, TILL_PREPARED } from './closing-testing';

const USUAL = { ...TILL, suggestedFloat: 34000 };

describe('closing float', () => {
  it('should read spaces and a decimal comma, and refuse anything else', () => {
    expect(toAmount('485 000')).toBe(485000);
    expect(toAmount('1200,5')).toBe(1200.5);
    expect(toAmount('0')).toBe(0);
    for (const text of ['', '-1', '1,234', 'abc', '12345678901234']) {
      expect(toAmount(text)).toBeNull();
    }
  });

  it('should suggest the last float written and prepare the rest', () => {
    expect(floatOf(USUAL, 963420, null)).toEqual({
      floatText: '34000',
      kept: 34000,
      toPrepare: 929420,
      floatInvalid: false,
      floatMissing: false,
    });
  });

  it('should never suggest more than the counted cash', () => {
    expect(floatOf(USUAL, 20000, null)).toMatchObject({ floatText: '20000', toPrepare: 0 });
    expect(floatOf(TILL, 0, null)).toMatchObject({ floatText: '0', floatMissing: false });
  });

  it('should ask for the float when nobody ever wrote one, or once it is erased', () => {
    expect(floatOf(TILL, null, null).floatMissing).toBe(false);
    expect(floatOf(TILL, 963420, null)).toMatchObject({ floatMissing: true, toPrepare: 0 });
    expect(floatOf(USUAL, 963420, ' ')).toMatchObject({ floatMissing: true, kept: null });
  });

  it('should refuse a float that is unreadable or larger than the counted cash', () => {
    for (const typed of ['963420,01', 'abc', '-5']) {
      expect(floatOf(USUAL, 963420, typed)).toMatchObject({ floatInvalid: true, toPrepare: 0 });
    }
  });

  it('should accept the whole till as float, then nothing is to prepare', () => {
    expect(floatOf(USUAL, 963420, '963 420')).toMatchObject({ kept: 963420, toPrepare: 0 });
  });

  it('should compute the float once the cash is prepared', () => {
    expect(floatOf(TILL_PREPARED, 486500, '10')).toMatchObject({ kept: 50000, toPrepare: 0 });
  });
});
