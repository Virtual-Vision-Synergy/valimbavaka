import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  output,
  viewChild,
} from '@angular/core';
import { Banknote, CreditCard, Smartphone, WalletCards } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { cashSuggestions } from '../../data-access/cash-suggestions';
import { PosCart } from '../../data-access/pos-cart';
import { PaymentMethod } from '../../data-access/pos-models';
import { KeypadKey, PosKeypad } from '../pos-keypad/pos-keypad';
import { PosSplit } from '../pos-split/pos-split';
import { countArticles } from '../../data-access/pos-pricing';

const PAYMENTS: readonly { value: PaymentMethod; icon: typeof Banknote }[] = [
  { value: 'CASH', icon: Banknote },
  { value: 'MVOLA', icon: Smartphone },
  { value: 'ORANGE_MONEY', icon: WalletCards },
  { value: 'CARD', icon: CreditCard },
];

/** Montant maximal saisissable au pavé (garde-fou contre une frappe en rafale). */
const MAX_RECEIVED = 99_999_999;

type BlockedReason = 'SELLER' | 'SPLIT_TOO_HIGH' | 'NO_CASH' | 'MISSING_CASH';

/**
 * Paiement (VTE-05, VTE-15), à côté du ticket : mode de règlement, espèces reçues et monnaie. « Encaisser » reste
 * actif quand il manque une saisie : la page amène alors au champ à remplir.
 */
@Component({
  selector: 'vvs-pos-payment',
  imports: [TranslatePipe, AriaryPipe, Icon, PosKeypad, PosSplit],
  templateUrl: './pos-payment.html',
  styleUrl: './pos-payment.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosPayment {
  protected readonly payments = PAYMENTS;
  protected readonly cart = inject(PosCart);
  /** Refus du serveur au dernier essai : reste affiché, le ticket est intact. */
  readonly failure = input<string | null>(null);
  /** Demande la fenêtre de vérification ; rien n'est encore enregistré. */
  readonly checkout = output();
  /** Revoir les articles : au téléphone, ils sont plus haut dans la page. */
  readonly ticketAsked = output();

  /** Part en espèces arrondie à l'ariary supérieur : le montant reçu se saisit sans décimale. */
  protected readonly exactAmount = computed(() => Math.ceil(this.cart.cashDue()));
  protected readonly suggestions = computed(() => cashSuggestions(this.exactAmount()));
  /** Une partie est payée en espèces : montant reçu et rendu sont demandés, dès le ticket vide pour rester en place. */
  protected readonly cashNeeded = computed(
    () => this.cart.cashDue() > 0 || (this.cart.isEmpty() && this.cart.payment() === 'CASH'),
  );
  /** Unités au ticket, rappelées dans la barre du bas sur un téléphone. */
  protected readonly articleCount = computed(() => countArticles(this.cart.priced()));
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
  /** Une saisie est fausse ; sinon il ne manque qu'une étape, et la consigne reste neutre. */
  protected readonly wrong = computed(
    () => this.blocked() === 'SPLIT_TOO_HIGH' || this.blocked() === 'MISSING_CASH',
  );
  private readonly payButton = viewChild.required<ElementRef<HTMLButtonElement>>('payButton');
  private readonly receivedField = viewChild<ElementRef<HTMLInputElement>>('receivedField');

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

  /** Entrée dans le montant reçu vaut « Encaisser ». */
  protected submit(event: Event): void {
    event.preventDefault();
    this.checkout.emit();
  }

  /** Amène au montant reçu quand il manque ou ne suffit pas. */
  focusReceived(): void {
    const field = this.receivedField()?.nativeElement;
    field?.focus();
    field?.select();
  }

  focusPay(): void {
    this.payButton().nativeElement.focus();
  }
}
