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
  /** Envois directs en cours sur cette page : gardés dans le stockage, pas montrés comme en attente (VTE-16). */
  private readonly sending = new Set<string>();

  readonly entries = this.stored.asReadonly();
  /** Opérations pas encore enregistrées par le serveur, en attente ou à traiter : la clôture les attend. */
  readonly unrecordedCount = computed(
    () => this.stored().filter((entry) => entry.url !== DISCARD_TRACE_URL).length,
  );

  /** Relit le stockage : un autre onglet du poste a pu y ajouter ou en retirer des saisies. */
  async reload(): Promise<void> {
    const entries = await this.storage.list();
    this.stored.set(
      entries
        .filter((entry) => !this.sending.has(entry.id))
        .map((entry) => (entry.networkFailure ? asPending(entry) : entry)),
    );
  }

  async put(entry: OutboxEntry): Promise<void> {
    await this.storage.put(entry);
    this.sending.delete(entry.id);
    await this.reload();
  }

  /**
   * Garde une saisie avant son envoi direct (VTE-16) : si la page est rechargée avant la réponse, elle repart d'ici.
   * Un stockage indisponible n'empêche pas d'envoyer.
   */
  async hold(entry: OutboxEntry): Promise<void> {
    this.sending.add(entry.id);
    try {
      await this.storage.put({ ...entry, sending: true });
    } catch {
      this.sending.delete(entry.id);
    }
  }

  /** Le serveur a répondu : plus rien à garder. Si l'effacement échoue, un renvoi reste sans effet (même clé). */
  async release(id: string): Promise<void> {
    try {
      await this.storage.remove(id);
      this.sending.delete(id);
    } catch {
      // La saisie reste masquée ici ; le serveur la reconnaîtra au prochain chargement de la page.
    }
  }

  /** L'écran n'attend plus la réponse : la saisie rejoint la file, qui la renvoie avec la même clé. */
  async handOver(id: string): Promise<void> {
    this.sending.delete(id);
    await this.reload();
  }

  async remove(id: string): Promise<void> {
    await this.storage.remove(id);
    await this.reload();
  }

  async clear(): Promise<void> {
    await this.storage.clear();
    this.sending.clear();
    this.stored.set([]);
  }
}
