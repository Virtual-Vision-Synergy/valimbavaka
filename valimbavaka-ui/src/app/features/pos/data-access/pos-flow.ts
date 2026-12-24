import { DOCUMENT, Injectable, computed, inject, signal } from '@angular/core';
import { FinishedSale, PosStep } from './finished-sale';

/** Étape de la vente en cours (VTE-11), refus du serveur et dernière vente terminée ; fourni par la page de caisse. */
@Injectable()
export class PosFlow {
  private readonly document = inject(DOCUMENT);
  private readonly current = signal<PosStep>('ITEMS');
  private readonly refusal = signal<string | null>(null);
  private readonly last = signal<FinishedSale | null>(null);

  readonly step = this.current.asReadonly();
  /** Pourquoi le serveur a refusé la vente au dernier essai. */
  readonly failure = this.refusal.asReadonly();
  readonly finished = this.last.asReadonly();
  /** Vente dont le reçu peut encore être remis ; aucune si elle attend le réseau. */
  readonly lastSale = computed(() => this.last()?.sale ?? null);

  toItems(): void {
    this.go('ITEMS');
  }

  toPayment(): void {
    this.go('PAYMENT');
  }

  finish(sale: FinishedSale): void {
    this.last.set(sale);
    this.go('DONE');
  }

  refuse(message: string | null): void {
    this.refusal.set(message);
  }

  /** Chaque étape commence en haut de la page : au téléphone, le ticket est loin sous les articles. */
  private go(step: PosStep): void {
    this.refusal.set(null);
    if (step !== this.current()) {
      this.current.set(step);
      this.document.defaultView?.scrollTo?.({ top: 0 });
    }
  }
}
