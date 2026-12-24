import { Injectable } from '@angular/core';
import { DeliveryOrderRDto, DriverRoundRDto } from './delivery-models';

interface KnownRound {
  readonly userId: string;
  readonly receivedAt: string;
  readonly round: DriverRoundRDto;
}

/**
 * Dernière tournée reçue du serveur, gardée pour le livreur qui perd le réseau en route (AUTH-05). En mémoire
 * seulement : les adresses et téléphones des clients ne restent pas sur l'appareil. Un autre compte ne la voit jamais.
 */
@Injectable({ providedIn: 'root' })
export class RoundMemory {
  private known: KnownRound | null = null;

  keep(userId: string, round: DriverRoundRDto): void {
    this.known = { userId, round, receivedAt: new Date().toISOString() };
  }

  /** Commande que le serveur vient d'enregistrer : la tournée gardée suit, sinon l'arrêt redeviendrait à faire. */
  update({ id, status, failureReason, paymentMethod }: DeliveryOrderRDto): void {
    if (this.known) {
      const { round } = this.known;
      const stops = round.stops.map((stop) =>
        stop.id === id ? { ...stop, status, failureReason, paymentMethod } : stop,
      );
      this.known = { ...this.known, round: { ...round, stops } };
    }
  }

  recall(userId: string, day: string): DriverRoundRDto | null {
    return this.known?.userId === userId && this.known.round.date === day
      ? { ...this.known.round, lastKnownAt: this.known.receivedAt }
      : null;
  }
}
