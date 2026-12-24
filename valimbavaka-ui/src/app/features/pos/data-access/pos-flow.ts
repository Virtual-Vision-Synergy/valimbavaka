import { DOCUMENT, Injectable, computed, inject, signal } from '@angular/core';
import { FinishedSale, PosStep } from './finished-sale';

/** Étape de la vente en cours (VTE-15), refus du serveur et dernière vente terminée ; fourni par la page de caisse. */
@Injectable()
export class PosFlow {
  private readonly document = inject(DOCUMENT);
  private readonly current = signal<PosStep>('FORM');
  private readonly refusal = signal<string | null>(null);
  private readonly last = signal<FinishedSale | null>(null);

  readonly step = this.current.asReadonly();
  /** Pourquoi le serveur a refusé la vente au dernier essai. */
  readonly failure = this.refusal.asReadonly();
  readonly finished = this.last.asReadonly();
  /** Vente dont le reçu peut encore être remis ; aucune si elle attend le réseau. */
  readonly lastSale = computed(() => this.last()?.sale ?? null);

  toForm(): void {
    this.go('FORM');
  }

  toCheck(): void {
    this.go('CHECK');
  }

  finish(sale: FinishedSale): void {
    this.last.set(sale);
    this.go('DONE');
  }

  refuse(message: string | null): void {
    this.refusal.set(message);
  }

  /** La vente suivante commence en haut de la page : au téléphone, le ticket est loin sous les articles. */
  private go(step: PosStep): void {
    this.refusal.set(null);
    if (this.current() === 'DONE' && step === 'FORM') {
      this.document.defaultView?.scrollTo?.({ top: 0 });
    }
    this.current.set(step);
  }
}
