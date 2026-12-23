import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { HeldTicket } from '../../../../shared/data-access/held-ticket-store';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { formatDecimal } from '../../../../shared/pipes/decimal-pipe';
import { heldTotal } from '../../data-access/held-ticket';
import { PosContextRDto } from '../../data-access/pos-models';

const TIME = new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' });
const DAY_AND_TIME = new Intl.DateTimeFormat('fr-FR', {
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
});

/** Heure du ticket, avec le jour s'il n'est pas d'aujourd'hui (un ticket survit à la nuit). */
function timeOf(heldAt: string): string {
  const date = new Date(heldAt);
  const today = date.toDateString() === new Date().toDateString();
  return (today ? TIME : DAY_AND_TIME).format(date);
}

/**
 * Tickets en attente du poste (VTE-06) dans un <dialog> modal natif (focus piégé, Échap = fermer) : reprendre ou
 * supprimer. Le parent l'affiche avec `@if` et rend le focus au bouton « En attente » à la fermeture.
 */
@Component({
  selector: 'vvs-pos-held-dialog',
  imports: [TranslatePipe, AriaryPipe, ConfirmDialog],
  templateUrl: './pos-held-dialog.html',
  styleUrl: './pos-held-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosHeldDialog {
  private readonly injector = inject(Injector);

  /** Sans ce droit, ce qui était offert redevient payant à la reprise (VTE-10). */
  private readonly canOffer = inject(AuthStore).hasPermission('sales.offer');

  readonly tickets = input.required<readonly HeldTicket[]>();
  /** Catalogue du moment : les totaux sont recalculés, jamais gardés avec le ticket. */
  readonly context = input.required<PosContextRDto>();
  /** Reprise en cours : le catalogue est relu. */
  readonly busy = input(false);
  readonly resumed = output<HeldTicket>();
  readonly removed = output<HeldTicket>();
  readonly closed = output();

  protected readonly toRemove = signal<HeldTicket | null>(null);
  protected readonly rows = computed(() =>
    this.tickets().map((ticket) => ({
      ticket,
      time: timeOf(ticket.heldAt),
      items: formatDecimal(ticket.lines.reduce((sum, line) => sum + line.quantity, 0)),
      names: ticket.lines
        .map((line) => `${formatDecimal(line.quantity)} × ${line.name}`)
        .join(', '),
      total: heldTotal(ticket, this.context(), this.canOffer),
    })),
  );
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    afterNextRender(() => {
      const element = this.dialog().nativeElement;
      if (typeof element.showModal === 'function') {
        element.showModal();
      } else {
        element.setAttribute('open', '');
      }
    });
  }

  protected confirmRemoval(ticket: HeldTicket): void {
    this.removed.emit(ticket);
    this.endRemoval();
  }

  /** La confirmation fermée, le focus revient dans la liste (le bouton d'origine a pu disparaître). */
  protected endRemoval(): void {
    this.toRemove.set(null);
    afterNextRender(() => this.dialog().nativeElement.querySelector('button')?.focus(), {
      injector: this.injector,
    });
  }
}
