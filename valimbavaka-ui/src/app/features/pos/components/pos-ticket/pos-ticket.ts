import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  output,
  viewChild,
} from '@angular/core';
import {
  Banknote,
  CreditCard,
  Gift,
  Minus,
  Plus,
  Smartphone,
  Tag,
  Trash2,
  WalletCards,
} from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { Icon } from '../../../../shared/components/icon/icon';
import {
  SegmentOption,
  SegmentedControl,
} from '../../../../shared/components/segmented-control/segmented-control';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { PosCart, PricedLine } from '../../data-access/pos-cart';
import { PaymentMethod, PosSeller, SaleChannel, SaleRDto } from '../../data-access/pos-models';
import { KeypadKey, PosKeypad } from '../pos-keypad/pos-keypad';
import { PosLastSale } from '../pos-last-sale/pos-last-sale';
import { PosSplit } from '../pos-split/pos-split';

const CHANNELS: readonly SegmentOption<SaleChannel>[] = [
  { value: 'SHOP', labelKey: 'pos.ticket.channel.SHOP' },
  { value: 'FACEBOOK', labelKey: 'pos.ticket.channel.FACEBOOK' },
  { value: 'PHONE', labelKey: 'pos.ticket.channel.PHONE' },
];

const PAYMENTS: readonly { value: PaymentMethod; icon: typeof Banknote }[] = [
  { value: 'CASH', icon: Banknote },
  { value: 'MVOLA', icon: Smartphone },
  { value: 'ORANGE_MONEY', icon: WalletCards },
  { value: 'CARD', icon: CreditCard },
];

/** Montant maximal saisissable au pavé (garde-fou contre une frappe en rafale). */
const MAX_RECEIVED = 99_999_999;

type BlockedReason = 'SELLER' | 'SPLIT_TOO_HIGH' | 'NO_CASH' | 'MISSING_CASH';

/** Ticket en cours (VTE-03 à VTE-06) : lignes, canal, remises, paiement et encaissement. */
@Component({
  selector: 'vvs-pos-ticket',
  imports: [TranslatePipe, AriaryPipe, Icon, SegmentedControl, PosKeypad, PosLastSale, PosSplit],
  templateUrl: './pos-ticket.html',
  styleUrl: './pos-ticket.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosTicket {
  protected readonly icons = { Gift, Minus, Plus, Tag, Trash2 };
  protected readonly cart = inject(PosCart);
  /** Offrir est réservé à l'administrateur (VTE-10) ; le serveur décide. */
  protected readonly canOffer = inject(AuthStore).hasPermission('sales.offer');

  readonly ticketNumber = input.required<number>();
  readonly cashierName = input.required<string>();
  readonly openedAt = input.required<string>();
  readonly sellers = input<readonly PosSeller[]>([]);
  /** Dernière vente enregistrée : son reçu est proposé tant que le ticket suivant est vide. */
  readonly lastSale = input<SaleRDto | null>(null);
  readonly checkout = output();
  readonly hold = output();
  /** Ouvre la saisie du code promo (bouton ou F6). */
  readonly promoCode = output();
  /** Code promo saisi, à faire vérifier par le serveur (VTE-04). */
  readonly promoCodeSubmit = output<string>();

  protected readonly channels = CHANNELS;
  protected readonly payments = PAYMENTS;
  protected readonly channel = this.cart.channel;
  /** Même forme que le numéro donné par le serveur (`VTE-0042`), présenté comme prévu : rien n'est enregistré. */
  protected readonly expectedNumber = computed(
    () => `VTE-${String(this.ticketNumber()).padStart(4, '0')}`,
  );
  /** Part en espèces arrondie à l'ariary supérieur : le montant reçu se saisit sans décimale. */
  protected readonly exactAmount = computed(() => Math.ceil(this.cart.cashDue()));
  /** Une partie au moins est payée en espèces : montant reçu et rendu sont demandés. */
  protected readonly cashNeeded = computed(
    () => this.cart.payment() === 'CASH' || this.cart.cashDue() > 0,
  );
  /** Ce qui empêche d'encaisser un ticket non vide, affiché à côté du bouton. */
  protected readonly blocked = computed<BlockedReason | null>(() => {
    if (this.cart.isEmpty() || this.cart.canCheckout()) {
      return null;
    }
    if (this.cart.seller() === null) {
      return 'SELLER';
    }
    if (this.cart.splitTooHigh()) {
      return 'SPLIT_TOO_HIGH';
    }
    return this.cart.received() === 0 ? 'NO_CASH' : 'MISSING_CASH';
  });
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

  protected cancelCode(): void {
    this.cart.promoEntry.set(false);
  }

  protected selectSeller(sellerId: string): void {
    this.cart.seller.set(sellerId || null);
  }

  protected selectPayment(method: PaymentMethod): void {
    this.cart.payment.set(method);
  }

  /** Saisie libre du montant reçu : seuls les chiffres comptent (« 60 000 » → 60000). */
  protected typeReceived(value: string): void {
    const digits = value.replace(/\D/g, '');
    this.cart.received.set(Math.min(MAX_RECEIVED, Number(digits || '0')));
  }

  protected receiveExact(): void {
    this.cart.received.set(this.exactAmount());
  }

  protected pressKey(key: KeypadKey): void {
    const current = this.cart.received();
    if (key === 'BACK') {
      this.cart.received.set(Math.floor(current / 10));
      return;
    }
    const next = Number(`${current === 0 ? '' : current}${key}`);
    this.cart.received.set(Math.min(MAX_RECEIVED, next));
  }
}
