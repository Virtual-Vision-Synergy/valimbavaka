import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { PageSlice, pageSlice } from './page-slice';

const upTo = (count: number): number[] => Array.from({ length: count }, (_, index) => index + 1);

describe('pageSlice', () => {
  const rows = signal<readonly number[]>([]);
  const filter = signal('ALL');
  let slice: PageSlice<number>;

  beforeEach(() => {
    localStorage.clear();
    rows.set(upTo(25));
    filter.set('ALL');
    slice = TestBed.runInInjectionContext(() => pageSlice('test', 10, rows, filter));
  });

  it('découpe la liste et garde le total de tout', () => {
    slice.page.set(3);

    expect(slice.items()).toEqual([21, 22, 23, 24, 25]);
    expect(slice.total()).toBe(25);
  });

  it('revient à la première page quand le filtre change', () => {
    slice.page.set(3);

    filter.set('LOW');

    expect(slice.page()).toBe(1);
  });

  it('garde la page quand une ligne change, recule quand la liste devient plus courte', () => {
    slice.page.set(3);

    rows.set(upTo(24));
    expect(slice.page()).toBe(3);

    rows.set(upTo(12));
    expect(slice.page()).toBe(2);
    expect(slice.items()).toEqual([11, 12]);
  });

  it('ne demande pas de pagination quand tout tient sur 10 lignes', () => {
    rows.set(upTo(10));
    expect(slice.paged()).toBe(false);

    rows.set(upTo(11));
    expect(slice.paged()).toBe(true);
  });
});
