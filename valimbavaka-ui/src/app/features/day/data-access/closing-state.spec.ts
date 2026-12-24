import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { ClosingState } from './closing-state';
import { OIL, SAVED_LINES, SOAP, blind, closingOf } from './closing-testing';
import { ClosingLineRDto, toDayClosing } from './day-models';

/** Comptage du stock (JR-09) : rien n'est prérempli, la vendeuse compte à l'aveugle, un écart s'explique. */
describe('ClosingState', () => {
  let sut: ClosingState;

  const start = (role: 'ADMIN' | 'SELLER', ...lines: ClosingLineRDto[]): void => {
    TestBed.configureTestingModule({ providers: [ClosingState] });
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    sut = TestBed.inject(ClosingState);
    load(...lines);
  };
  const load = (...lines: ClosingLineRDto[]): void =>
    sut.data.set(toDayClosing(closingOf(lines.length ? lines : [SOAP, OIL])));
  const soap = () => sut.rows()[0];

  it('should leave every count empty and to be typed', () => {
    start('ADMIN');

    expect(sut.rows().map((row) => row.text)).toEqual(['', '']);
    expect(sut.toCount()).toHaveLength(2);
    expect(sut.blocking()).toHaveLength(2);
    expect(sut.toCountsRequest()).toBeNull();
  });

  it('should send only the lines typed since the last save', () => {
    start('ADMIN');

    sut.setCount('SHOP:soap', '14');

    expect(soap()).toMatchObject({ state: 'MATCHED', gap: 0, unsaved: true });
    expect(sut.toCountsRequest()).toEqual({
      counts: [
        { locationId: 'store-id', articleId: 'soap', counted: 14, reason: null, note: null },
      ],
    });
  });

  it('should send a gap without its reason, never half an explanation', () => {
    start('SELLER', { ...SOAP, status: 'UNEXPLAINED', counted: 12 });

    sut.setReason('SHOP:soap', 'BREAKAGE');

    expect(soap()).toMatchObject({ state: 'GAP', gap: -2, unexplained: true, unsaved: false });
    expect(sut.blocking()).toHaveLength(1);

    sut.setNote('SHOP:soap', '  Deux flacons tombés ');

    expect(soap().state).toBe('EXPLAINED');
    expect(sut.toCountsRequest()?.counts[0]).toMatchObject({
      counted: 12,
      reason: 'BREAKAGE',
      note: 'Deux flacons tombés',
    });
  });

  it('should accept a reason without a note from the administrator', () => {
    start('ADMIN');
    sut.setCount('SHOP:soap', '12');

    sut.setReason('SHOP:soap', 'ENTRY_ERROR');

    expect(soap().unexplained).toBe(false);
  });

  it('should say nothing of the gap while the seller counts blind', () => {
    start('SELLER', blind(SOAP));

    sut.setCount('SHOP:soap', '12');

    expect(soap()).toMatchObject({ state: 'TYPED', gap: null, unexplained: false });
    expect(sut.gaps()).toHaveLength(0);
  });

  it.each(['RECOUNT', 'MOVED'] as const)('should empty the field of a line to %s', (status) => {
    start('SELLER', { ...blind(SOAP), status, counted: 12 });

    expect(soap()).toMatchObject({ text: '', state: status });
    expect(sut.blocking()).toHaveLength(1);
  });

  it('should empty the field once the server asks for another count', () => {
    start('SELLER', blind(SOAP));
    sut.setCount('SHOP:soap', '12');
    const request = sut.toCountsRequest()!;

    sut.accepted(request);
    load({ ...blind(SOAP), status: 'RECOUNT', counted: 12 });

    expect(soap()).toMatchObject({ text: '', state: 'RECOUNT', unsaved: false });
  });

  it('should keep what is typed when the same day is read again', () => {
    start('ADMIN');
    sut.setCount('SHOP:soap', '13');

    load({ ...SOAP, theoretical: 13 }, OIL);

    expect(soap()).toMatchObject({ text: '13', gap: 0 });
  });

  it('should keep what is typed when a reading fails before the next one', () => {
    start('ADMIN');
    sut.setCount('SHOP:soap', '13');

    sut.data.set(undefined);
    expect(sut.rows()).toHaveLength(0);
    load(SOAP, OIL);

    expect(soap()).toMatchObject({ text: '13', gap: -1 });
  });

  it('should forget what is typed when the day changes', () => {
    start('ADMIN');
    sut.setCount('SHOP:soap', '13');

    sut.data.set(toDayClosing({ ...closingOf([SOAP, OIL]), businessDate: '2026-11-12' }));

    expect(soap().text).toBe('');
  });

  it('should offer three reasons to a seller, and every reason to the administrator', () => {
    start('SELLER');
    expect(sut.reasonsFor(-1)).toEqual(['BREAKAGE', 'LOSS', 'OTHER']);

    TestBed.resetTestingModule();
    start('ADMIN');
    expect(sut.reasonsFor(-1)).toEqual(['BREAKAGE', 'LOSS', 'ENTRY_ERROR', 'SAMPLE', 'OTHER']);
  });

  it('should not offer a breakage or a theft for an article in excess', () => {
    start('SELLER', { ...SOAP, status: 'UNEXPLAINED', counted: 12 });
    expect(sut.reasonsFor(2)).toEqual(['OTHER']);
    sut.setReason('SHOP:soap', 'BREAKAGE');

    sut.setCount('SHOP:soap', '16');

    expect(soap()).toMatchObject({ gap: 2, reason: null, unexplained: true });
  });

  it('should refuse a quantity that is unreadable, negative or too precise', () => {
    start('ADMIN');

    for (const text of ['abc', '-1', '1,2345']) {
      sut.setCount('SHOP:soap', text);
      expect(soap().state).toBe('INVALID');
      expect(sut.hasInvalid()).toBe(true);
    }
    sut.setCount('SHOP:soap', '13,5');
    expect(soap()).toMatchObject({ counted: 13.5, gap: -0.5 });
  });

  it('should have nothing left once every count is saved and explained', () => {
    start('ADMIN', ...SAVED_LINES);

    expect(sut.rows().map((row) => row.state)).toEqual(['EXPLAINED', 'MATCHED']);
    expect(sut.blocking()).toHaveLength(0);
    expect(sut.unsaved()).toHaveLength(0);
  });
});
