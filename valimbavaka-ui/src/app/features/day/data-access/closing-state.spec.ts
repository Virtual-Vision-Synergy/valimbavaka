import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { ClosingState } from './closing-state';
import { OIL, SAVED_LINES, SOAP, closingOf } from './closing-testing';
import { ClosingLineRDto, toDayClosing } from './day-models';

/** Comptage du stock (JR-11) : l'attendu est proposé à tous, un écart a son motif. */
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

  it.each(['ADMIN', 'SELLER'] as const)('should propose what is expected to the %s', (role) => {
    start(role);

    expect(sut.rows().map((row) => row.text)).toEqual(['14', '6']);
    expect(soap()).toMatchObject({ state: 'TO_COUNT', gap: 0, unsaved: true });
    expect(sut.toCount()).toHaveLength(2);
    expect(sut.blocking()).toHaveLength(2);
    expect(sut.toCountsRequest()?.counts.map((count) => count.counted)).toEqual([14, 6]);
  });

  it('should not propose a negative stock', () => {
    start('ADMIN', { ...SOAP, theoretical: -2 });

    expect(soap()).toMatchObject({ text: '', state: 'TO_COUNT', unsaved: false });
  });

  it('should not invent a count on a closed day', () => {
    start('ADMIN');

    sut.data.set(toDayClosing(closingOf([SOAP], 'CLOSED')));

    expect(soap().text).toBe('');
  });

  it('should send only the lines changed since the last save', () => {
    start('ADMIN', SOAP, SAVED_LINES[1]);

    sut.setCount('SHOP:soap', '14');

    expect(soap()).toMatchObject({ state: 'MATCHED', gap: 0, unsaved: true });
    expect(sut.toCountsRequest()).toEqual({
      counts: [
        { locationId: 'store-id', articleId: 'soap', counted: 14, reason: null, note: null },
      ],
    });
  });

  it('should let a seller give a loss without writing a note', () => {
    start('SELLER', { ...SOAP, status: 'UNEXPLAINED', counted: 12 });
    expect(soap()).toMatchObject({ state: 'GAP', gap: -2, unexplained: true, unsaved: false });

    sut.setReason('SHOP:soap', 'LOSS');

    expect(soap().state).toBe('EXPLAINED');
    expect(sut.toCountsRequest()?.counts[0]).toMatchObject({
      counted: 12,
      reason: 'LOSS',
      note: null,
    });
  });

  it('should ask a seller what "other" means before sending it', () => {
    start('SELLER', { ...SOAP, status: 'UNEXPLAINED', counted: 16 });

    sut.setReason('SHOP:soap', 'OTHER');
    expect(soap()).toMatchObject({ gap: 2, unexplained: true, unsaved: false });

    sut.setNote('SHOP:soap', '  Retrouvés en réserve ');
    expect(sut.toCountsRequest()?.counts[0].note).toBe('Retrouvés en réserve');
  });

  it('should accept a reason without a note from the administrator', () => {
    start('ADMIN');
    sut.setCount('SHOP:soap', '12');

    sut.setReason('SHOP:soap', 'ENTRY_ERROR');

    expect(soap().unexplained).toBe(false);
  });

  it('should empty the field of a line whose stock moved since the count', () => {
    start('SELLER', { ...SOAP, status: 'MOVED', counted: 12 });

    expect(soap()).toMatchObject({ text: '', state: 'MOVED', unsaved: false });
    expect(sut.blocking()).toHaveLength(1);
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

    expect(soap().text).toBe('14');
  });

  it('should offer a breakage or a loss to a seller, and every reason to the administrator', () => {
    start('SELLER');
    expect(sut.reasonsFor(-1)).toEqual(['BREAKAGE', 'LOSS']);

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
