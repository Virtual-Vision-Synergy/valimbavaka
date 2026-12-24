import { WritableSignal, effect, signal } from '@angular/core';

/** Lignes par page proposées sous un tableau ; le serveur refuse plus de 100. */
export const PAGE_SIZES: readonly number[] = [10, 20, 50, 100];
/** Grilles de cartes : des multiples de 12, pour des rangées pleines en 2, 3 ou 4 colonnes. */
export const CARD_PAGE_SIZES: readonly number[] = [12, 24, 48, 96];

const KEY_PREFIX = 'vvs-page-size:';

/**
 * Nombre de lignes par page d'une liste (SYS-15), gardé sur ce poste sous le nom `list`. Une valeur absente, abîmée
 * ou qui n'est plus proposée laisse `fallback` ; sans stockage local, le choix ne vit que le temps de la page.
 * À appeler dans un contexte d'injection (champ d'un composant).
 */
export function rememberedPageSize(
  list: string,
  fallback: number,
  sizes = PAGE_SIZES,
): WritableSignal<number> {
  const key = KEY_PREFIX + list;
  let kept = readSize(key, sizes) ?? fallback;
  const size = signal(kept);
  effect(() => {
    if (size() !== kept) {
      kept = size();
      writeSize(key, kept);
    }
  });
  return size;
}

function readSize(key: string, sizes: readonly number[]): number | undefined {
  try {
    // eslint-disable-next-line no-restricted-globals -- préférence d'affichage, rien de sensible (§9)
    const stored = Number(localStorage.getItem(key));
    return sizes.find((size) => size === stored);
  } catch {
    return undefined;
  }
}

function writeSize(key: string, size: number): void {
  try {
    // eslint-disable-next-line no-restricted-globals -- préférence d'affichage, rien de sensible (§9)
    localStorage.setItem(key, String(size));
  } catch {
    // Stockage bloqué ou plein : le choix reste en mémoire.
  }
}
