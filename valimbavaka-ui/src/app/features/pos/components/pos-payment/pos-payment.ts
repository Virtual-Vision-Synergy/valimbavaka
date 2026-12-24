import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  viewChild,
} from '@angular/core';
import { ArrowLeft, Banknote, CreditCard, Smartphone, WalletCards } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { cashSuggestions } from '../../data-access/cash-suggestions';
import { PosCart } from '../../data-access/pos-cart';
import { PaymentMethod } from '../../data-access/pos-models';
import { KeypadKey, PosKeypad } from '../pos-keypad/pos-keypad';
import { PosSplit } from '../pos-split/pos-split';

const PAYMENTS: readonly { value: PaymentMethod; icon: typeof Banknote }[] = [
  { value: 'CASH', icon: Banknote },
  { value: 'MVOLA', icon: Smartphone },
  { value: 'ORANGE_MONEY', icon: WalletCards },
  { value: 'CARD', icon: CreditCard },
];

/** Montant maximal saisissable au pavé (garde-fou contre une frappe en rafale). */
const MAX_RECEIVED = 99_999_999;

type BlockedReason = 'SPLIT_TOO_HIGH' | 'NO_CASH' | 'MISSING_CASH';

/** Paiement (VTE-05, VTE-11) : mode de règlement, espèces reçues et monnaie, puis encaissement. */
@Component({
  selector: 'vvs-pos-payment',
  imports: [TranslatePipe, AriaryPipe, Icon, PosKeypad, PosSplit],
  templateUrl: './pos-payment.html',
  styleUrl: './pos-payment.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosPayment {
  protected readonly icons = { ArrowLeft };
  protected readonly payments = PAYMENTS;
  protected readonly cart = inject(PosCart);
  /** Refus du serveur au dernier essai : reste affiché, le ticket est intact. */
  readonly failure = input<string | null>(null);
  readonly checkout = output();
  readonly back = output();
  readonly hold = output();

  /** Part en espèces arrondie à l'ariary supérieur : le montant reçu se saisit sans décimale. */
  protected readonly exactAmount = computed(() => Math.ceil(this.cart.cashDue()));
  protected readonly suggestions = computed(() => cashSuggestions(this.exactAmount()));
  /** Une partie au moins est payée en espèces : montant reçu et rendu sont demandés. */
  protected readonly cashNeeded = computed(() => this.cart.cashDue() > 0);
  /** Paiement électronique : l'argent doit être arrivé avant d'encaisser. */
  protected readonly toCheck = computed(() =>
    this.cart.payment() === 'CASH' ? null : this.cart.payment(),
  );
  protected readonly blocked = computed<BlockedReason | null>(() => {
    if (this.cart.canCheckout()) {
      return null;
    }
    if (this.cart.splitTooHigh()) {
      return 'SPLIT_TOO_HIGH';
    }
    return this.cart.received() === 0 ? 'NO_CASH' : 'MISSING_CASH';
  });
  private readonly document = inject(DOCUMENT);
  private readonly heading = viewChild.required<ElementRef<HTMLElement>>('heading');
  private readonly receivedField = viewChild<ElementRef<HTMLInputElement>>('receivedField');

  constructor() {
    afterNextRender(() => this.focusFirst());
  }

  protected selectPayment(method: PaymentMethod): void {
    this.cart.payment.set(method);
  }

  /** Saisie libre du montant reçu : seuls les chiffres comptent (« 60 000 » → 60000). */
  protected typeReceived(value: string): void {
    this.receive(Number(value.replace(/\D/g, '') || '0'));
  }

  protected receive(amount: number): void {
    this.cart.received.set(Math.min(MAX_RECEIVED, amount));
  }

  protected pressKey(key: KeypadKey): void {
    const current = this.cart.received();
    if (key === 'BACK') {
      this.receive(Math.floor(current / 10));
      return;
    }
    this.receive(Number(`${current === 0 ? '' : current}${key}`));
  }

  /** Entrée dans le montant reçu encaisse, si le compte est bon. */
  protected submit(event: Event): void {
    event.preventDefault();
    if (this.cart.canCheckout()) {
      this.checkout.emit();
    }
  }

  /** Au clavier, le curseur va droit au montant reçu ; au doigt, il ouvrirait le clavier de l'écran pour rien. */
  private focusFirst(): void {
    const touch = this.document.defaultView?.matchMedia?.('(pointer: coarse)').matches ?? false;
    const field = this.receivedField()?.nativeElement;
    (field && !touch ? field : this.heading().nativeElement).focus();
  }
}
