import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { CARD_PAGE_SIZES, rememberedPageSize } from './page-size';

const KEY = 'vvs-page-size:articles';

describe('rememberedPageSize', () => {
  const open = (sizes?: readonly number[]) =>
    TestBed.runInInjectionContext(() => rememberedPageSize('articles', sizes ? 12 : 10, sizes));

  beforeEach(() => localStorage.clear());
  afterEach(() => vi.restoreAllMocks());

  it('part de la taille de l’écran sans rien enregistrer', () => {
    const size = open();
    TestBed.tick();

    expect(size()).toBe(10);
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it('garde le choix pour la prochaine ouverture de la même liste', () => {
    open().set(50);
    TestBed.tick();

    expect(localStorage.getItem(KEY)).toBe('50');
    expect(open()()).toBe(50);
  });

  it('retient aussi un retour à la taille de départ', () => {
    const size = open();
    size.set(50);
    TestBed.tick();
    size.set(10);
    TestBed.tick();

    expect(localStorage.getItem(KEY)).toBe('10');
  });

  it.each(['abc', '', '0', '-10', '1000', '12'])('ignore la valeur gardée « %s »', (stored) => {
    localStorage.setItem(KEY, stored);

    expect(open()()).toBe(10);
  });

  it('valide la valeur gardée avec les tailles de la grille', () => {
    localStorage.setItem(KEY, '24');

    expect(open(CARD_PAGE_SIZES)()).toBe(24);
  });

  it('fonctionne sans stockage local', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('bloqué');
    });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('bloqué');
    });

    const size = open();
    size.set(100);

    expect(() => TestBed.tick()).not.toThrow();
    expect(size()).toBe(100);
  });
});
