import { TestBed } from '@angular/core/testing';
import { ClosingState } from './closing-state';
import { ClosingLine, DayClosing } from './day-models';

/** Savon entré directement en boutique dans la journée : 10 reçus, 3 vendus, rien le matin. */
const RECEIVED: ClosingLine = {
  articleId: 'soap',
  reference: 'ART-0031',
  name: 'Savon noir',
  opening: 0,
  received: 10,
  transferred: 0,
  returned: 0,
  sold: 3,
  delivered: 0,
  salon: 0,
  shooting: 0,
  counted: 7,
  reason: null,
  saved: false,
};

function closing(line: ClosingLine): DayClosing {
  return {
    date: '2026-12-23',
    status: 'OPEN',
    locations: [{ location: 'SHOP', locationId: 'store-id', lines: [line] }],
  };
}

describe('ClosingState', () => {
  let sut: ClosingState;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ClosingState] });
    sut = TestBed.inject(ClosingState);
  });

  it('ne demande aucun motif pour un article reçu en boutique dans la journée', () => {
    sut.data.set(closing(RECEIVED));

    expect(sut.rows()[0].theoretical).toBe(7);
    expect(sut.rows()[0].gap).toBe(0);
    expect(sut.missingReasons()).toBe(0);
    expect(sut.corrected()).toBe(0);
  });

  it('demande un motif quand le comptage diffère de ce qui a été reçu et vendu', () => {
    sut.data.set(closing(RECEIVED));

    sut.setCount(sut.rows()[0].key, '6');

    expect(sut.rows()[0].gap).toBe(-1);
    expect(sut.missingReasons()).toBe(1);
    expect(sut.corrected()).toBe(1);
  });
});
