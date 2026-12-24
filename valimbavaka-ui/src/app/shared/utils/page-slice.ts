import { Signal, WritableSignal, computed, linkedSignal } from '@angular/core';
import { PAGE_SIZES, rememberedPageSize } from './page-size';

/** Page affichée d'une liste déjà chargée en entier. */
export interface PageSlice<T> {
  readonly page: WritableSignal<number>;
  readonly size: WritableSignal<number>;
  readonly total: Signal<number>;
  readonly items: Signal<readonly T[]>;
  /** Faux tant que tout tient sur la plus petite page : la pagination ne servirait à rien. */
  readonly paged: Signal<boolean>;
}

/**
 * Découpe en pages une liste déjà chargée (SYS-15) : les totaux de l'écran restent calculés sur `rows`. La page
 * revient à 1 quand `reset` change (un filtre) et recule si la liste devient plus courte. Même contexte d'appel que
 * `rememberedPageSize`.
 */
export function pageSlice<T>(
  list: string,
  fallback: number,
  rows: Signal<readonly T[]>,
  reset: () => unknown = () => null,
): PageSlice<T> {
  const size = rememberedPageSize(list, fallback);
  const total = computed(() => rows().length);
  const lastPage = computed(() => Math.max(1, Math.ceil(total() / size())));
  const page = linkedSignal<{ reset: unknown; last: number }, number>({
    source: () => ({ reset: reset(), last: lastPage() }),
    computation: ({ reset: criterion, last }, previous) =>
      previous && previous.source.reset === criterion ? Math.min(previous.value, last) : 1,
  });
  const items = computed(() => rows().slice((page() - 1) * size(), page() * size()));
  const paged = computed(() => total() > PAGE_SIZES[0]);
  return { page, size, total, items, paged };
}
