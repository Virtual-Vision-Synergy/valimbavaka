import { Injectable, computed, inject, signal } from '@angular/core';
import { OutboxEntry } from './outbox-models';
import { asPending } from './outbox-failure';
import { OutboxStorage } from './outbox-storage';

/** Adresse de la trace d'un abandon : une information pour le journal, pas une opération à ne pas perdre. */
export const DISCARD_TRACE_URL = '/api/v1/sync/discards';

/** Saisies gardées sur ce poste, tous comptes confondus, relues depuis le stockage (SYS-17). */
@Injectable({ providedIn: 'root' })
export class OutboxStore {
  private readonly storage = inject(OutboxStorage);
  private readonly stored = signal<readonly OutboxEntry[]>([]);

  readonly entries = this.stored.asReadonly();
  /** Opérations pas encore enregistrées par le serveur, en attente ou à traiter : la clôture les attend. */
  readonly unrecordedCount = computed(
    () => this.stored().filter((entry) => entry.url !== DISCARD_TRACE_URL).length,
  );

  /** Relit le stockage : un autre onglet du poste a pu y ajouter ou en retirer des saisies. */
  async reload(): Promise<void> {
    const entries = await this.storage.list();
    this.stored.set(entries.map((entry) => (entry.networkFailure ? asPending(entry) : entry)));
  }

  async put(entry: OutboxEntry): Promise<void> {
    await this.storage.put(entry);
    await this.reload();
  }

  async remove(id: string): Promise<void> {
    await this.storage.remove(id);
    await this.reload();
  }

  async clear(): Promise<void> {
    await this.storage.clear();
    this.stored.set([]);
  }
}
