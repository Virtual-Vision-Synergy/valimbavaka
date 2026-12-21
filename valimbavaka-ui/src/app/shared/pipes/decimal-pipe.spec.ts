import { DecimalPipe } from './decimal-pipe';

describe('DecimalPipe', () => {
  const sut = new DecimalPipe();

  it('should write decimals with a comma', () => {
    expect(sut.transform(2.5)).toBe('2,5');
    expect(sut.transform(-1.125)).toBe('-1,125');
  });

  it('should leave whole numbers without decimals', () => {
    expect(sut.transform(0)).toBe('0');
    expect(sut.transform(5)).toBe('5');
  });
});
