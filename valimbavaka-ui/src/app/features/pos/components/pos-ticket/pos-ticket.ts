import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { Gift, Minus, Plus, Tag, Trash2 } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { Icon } from '../../../../shared/components/icon/icon';
import {
  SegmentOption,
  SegmentedControl,
} from '../../../../shared/components/segmented-control/segmented-control';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe, formatDecimal } from '../../../../shared/pipes/decimal-pipe';
import { PosCart, PricedLine } from '../../data-access/pos-cart';
import { PosSeller, SaleChannel, SaleRDto } from '../../data-access/pos-models';
import { PosLastSale } from '../pos-last-sale/pos-last-sale';
import { PosSpecial } from '../pos-special/pos-special';

const CHANNELS: readonly SegmentOption<SaleChannel>[] = [
  { value: 'SHOP', labelKey: 'pos.ticket.channel.SHOP' },
  { value: 'FACEBOOK', labelKey: 'pos.ticket.channel.FACEBOOK' },
  { value: 'PHONE', labelKey: 'pos.ticket.channel.PHONE' },
];

/** Ticket en cours (VTE-03 à VTE-06) : lignes, canal, vendeuse et remises. Le paiement se saisit à côté (VTE-15). */
@Component({
  selector: 'vvs-pos-ticket',
  imports: [
    TranslatePipe,
    AriaryPipe,
    DecimalPipe,
    Icon,
    SegmentedControl,
    ConfirmDialog,
    PosLastSale,
    PosSpecial,
  ],
  templateUrl: './pos-ticket.html',
  styleUrl: './pos-ticket.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosTicket {
  protected readonly icons = { Gift, Minus, Plus, Tag, Trash2 };
  protected readonly cart = inject(PosCart);
  private readonly toast = inject(ToastService);
  /** Offrir est réservé à l'administrateur (VTE-10) ; le serveur décide. */
  protected readonly canOffer = inject(AuthStore).hasPermission('sales.offer');

  readonly ticketNumber = input.required<number>();
  readonly cashierName = input.required<string>();
  readonly openedAt = input.required<string>();
  readonly sellers = input<readonly PosSeller[]>([]);
  /** Dernière vente enregistrée : son reçu est proposé tant que le ticket suivant est vide. */
  readonly lastSale = input<SaleRDto | null>(null);
  readonly hold = output();
  /** Ouvre la saisie du code promo (bouton ou F6). */
  readonly promoCode = output();
  /** Code promo saisi, à faire vérifier par le serveur (VTE-04). */
  readonly promoCodeSubmit = output<string>();

  protected readonly channels = CHANNELS;
  protected readonly channel = this.cart.channel;
  /** Même forme que le numéro donné par le serveur (`VTE-0042`), présenté comme prévu : rien n'est enregistré. */
  protected readonly expectedNumber = computed(
    () => `VTE-${String(this.ticketNumber()).padStart(4, '0')}`,
  );
  /** Vrai pendant la demande de confirmation avant de vider le ticket. */
  protected readonly emptying = signal(false);
  private readonly ticket = viewChild.required<ElementRef<HTMLElement>>('ticket');
  private readonly sellerField = viewChild.required<ElementRef<HTMLSelectElement>>('sellerField');
  private readonly codeField = viewChild<ElementRef<HTMLInputElement>>('codeField');

  constructor() {
    effect(() => {
      if (this.cart.promoEntry()) {
        this.codeField()?.nativeElement.focus();
      }
    });
  }

  /** Libellé de la remise d'une ligne : pourcentage, unité offerte (« 2 achetés, 1 offert ») ou montant retiré. */
  protected discountKey(line: PricedLine): string {
    if (line.rate) {
      return 'pos.ticket.lineDiscount';
    }
    return line.offered ? 'pos.ticket.lineDiscountFree' : 'pos.ticket.lineDiscountAmount';
  }

  protected submitCode(event: Event): void {
    event.preventDefault();
    const code = this.codeField()?.nativeElement.value.trim() ?? '';
    if (code) {
      this.promoCodeSubmit.emit(code);
    }
  }

  /** Sur un téléphone, le ticket est sous tout le catalogue : la barre du bas y descend. */
  showLines(): void {
    this.ticket().nativeElement.scrollIntoView?.({ block: 'start' });
  }

  /** Amène à la vendeuse quand il ne manque qu'elle. */
  focusSeller(): void {
    this.sellerField().nativeElement.focus();
  }

  protected cancelCode(): void {
    this.cart.promoEntry.set(false);
  }

  protected selectSeller(sellerId: string): void {
    this.cart.seller.set(sellerId || null);
  }

  /**
   * Quantité tapée au clavier ; au-delà du stock, la ligne prend tout ce qui reste et le dit. « 1,5 » reste 1,5 pour un
   * article au kilo ou au litre ; à la pièce, la quantité ne change pas et l'écran dit pourquoi (VTE-19).
   */
  protected typeQuantity(line: PricedLine, field: HTMLInputElement): void {
    const typed = Number(field.value.replace(/\s/g, '').replace(',', '.')) || 0;
    const kept = this.cart.setQuantity(line.article.id, typed);
    field.value = formatDecimal(kept);
    if (!line.article.isDivisible && !Number.isInteger(typed)) {
      this.toast.show('pos.toast.wholeOnly', { name: line.article.name }, 'warning');
    } else if (typed > kept) {
      const params = { name: line.article.name, stock: formatDecimal(kept) };
      this.toast.show('pos.toast.quantityLimited', params, 'warning');
    }
  }

  protected emptyCart(): void {
    this.emptying.set(false);
    this.cart.clear();
  }
}
