import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, catchError, of, tap } from 'rxjs';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { HeldTicket, HeldTicketStore } from '../../../../shared/data-access/held-ticket-store';
import { PosCatalog } from '../../components/pos-catalog/pos-catalog';
import { PosDone } from '../../components/pos-done/pos-done';
import { PosHeldDialog } from '../../components/pos-held-dialog/pos-held-dialog';
import { PosPayment } from '../../components/pos-payment/pos-payment';
import { PosRecap } from '../../components/pos-recap/pos-recap';
import { PosSteps } from '../../components/pos-steps/pos-steps';
import { PosTicket } from '../../components/pos-ticket/pos-ticket';
import { afterSale, finishSale } from '../../data-access/finished-sale';
import { resumableLines, toHeldTicket } from '../../data-access/held-ticket';
import { PosCart } from '../../data-access/pos-cart';
import { PosFlow } from '../../data-access/pos-flow';
import {
  toPosPromotion,
  toSaleWDto,
  withOtherPayments,
  withPromoCode,
  withSpecialDiscount,
} from '../../data-access/pos-mapping';
import { PosArticleRDto, PosContextRDto, SaleRDto } from '../../data-access/pos-models';
import { PosService } from '../../data-access/pos-service';
import { ShortcutAction, shortcutAction } from '../../data-access/pos-shortcuts';

/**
 * Poste de caisse (VTE-02 à VTE-06) en trois étapes (VTE-11) : articles, paiement, terminé. L'écran s'adapte au
 * pointeur (pavé numérique et cibles 44 px au doigt, raccourcis F2/F6/F8/F12 et Échap au clavier).
 */
@Component({
  selector: 'vvs-pos-page',
  imports: [
    TranslatePipe,
    PageHeader,
    ListState,
    PosCatalog,
    PosDone,
    PosHeldDialog,
    PosPayment,
    PosRecap,
    PosSteps,
    PosTicket,
  ],
  providers: [PosCart, PosFlow],
  templateUrl: './pos-page.html',
  styleUrl: './pos-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown)': 'onKeydown($event)' },
})
export class PosPage {
  private readonly posService = inject(PosService);
  private readonly toast = inject(ToastService);
  private readonly injector = inject(Injector);
  private readonly document = inject(DOCUMENT);
  private readonly destroyRef = inject(DestroyRef);
  private readonly canOffer = inject(AuthStore).hasPermission('sales.offer');
  /** Tickets en attente de ce poste (VTE-06), partagés avec la clôture du jour. */
  protected readonly held = inject(HeldTicketStore);
  protected readonly cart = inject(PosCart);
  protected readonly flow = inject(PosFlow);
  private readonly catalog = viewChild(PosCatalog);
  private readonly heldButton = viewChild<ElementRef<HTMLButtonElement>>('heldButton');

  protected readonly context = rxResource({
    stream: () =>
      this.posService.context().pipe(
        tap((ctx) => {
          this.cart.start(ctx.articles, ctx.promotions, [], 0);
          this.cart.seller.set(ctx.defaultSellerId);
        }),
      ),
  });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  protected readonly loaded = computed(() =>
    this.context.hasValue() ? this.context.value() : undefined,
  );
  /** Numéro que prendrait la prochaine vente ; mettre un ticket en attente ne le consomme pas. */
  protected readonly ticketNumber = computed(() => this.loaded()?.ticketNumber ?? 0);
  protected readonly heldOpen = signal(false);
  /** Vrai pendant la relecture du catalogue qui précède une reprise. */
  protected readonly resuming = signal(false);
  /** Vrai pendant l'envoi : un second F12 n'enregistre pas la vente deux fois. */
  protected readonly submitting = this.cart.locked;

  protected onKeydown(event: KeyboardEvent): void {
    const action = shortcutAction(event);
    const useless = action === 'back' && this.flow.step() !== 'PAYMENT';
    if (!action || useless || !this.loaded() || this.heldOpen()) {
      return;
    }
    event.preventDefault();
    this.run(action);
  }

  protected pick(article: PosArticleRDto): void {
    if (this.submitting()) {
      this.toast.show('pos.toast.busy', {}, 'warning');
      return;
    }
    this.cart.add(article);
  }

  /** Passe au paiement (VTE-11) : il faut au moins un article et la vendeuse. */
  protected toPayment(): void {
    if (this.cart.readyToPay()) {
      this.cart.promoEntry.set(false);
      this.flow.toPayment();
      return;
    }
    const key = this.cart.isEmpty() ? 'pos.toast.ticketEmpty' : 'pos.toast.sellerRequired';
    this.toast.show(key, {}, 'warning');
  }

  /** Revient aux articles : le ticket, le mode de règlement et le montant reçu sont gardés. */
  protected toItems(): void {
    if (!this.submitting()) {
      this.flow.toItems();
    }
  }

  /** Enregistre la vente (VTE-01) : canal, vendeuse, règlement et lignes ; le serveur fixe prix et numéro. */
  protected checkout(): void {
    const sellerId = this.cart.seller();
    const channelId = this.loaded()?.channelIds[this.cart.channel()];
    if (this.submitting() || this.resuming()) {
      return;
    }
    if (!sellerId || !channelId || !this.cart.canCheckout()) {
      this.toast.show('pos.toast.cannotCheckout', {}, 'warning');
      return;
    }
    this.flow.refuse(null);
    this.submitting.set(true);
    const sold = toSaleWDto(channelId, sellerId, this.cart.payment(), this.cart.priced());
    const paid = withOtherPayments(sold, this.cart.otherPayments());
    const priced = withPromoCode(paid, this.cart.appliedCode());
    const body = withSpecialDiscount(priced, this.cart.specialAmount());
    this.posService.record(body).subscribe({
      next: (result) => this.recorded(result),
      error: (error: unknown) => {
        this.submitting.set(false);
        this.flow.refuse(errorMessage(error));
        this.refreshCatalog();
      },
    });
  }

  /** Après un refus, relit prix et stock : la vendeuse voit tout de suite quel article manque. */
  private refreshCatalog(): void {
    this.posService
      .context()
      .pipe(
        catchError(() => EMPTY),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((ctx) => {
        this.context.set(ctx);
        this.cart.refresh(ctx.articles);
      });
  }

  /**
   * Met le ticket en attente sur ce poste (VTE-06) : aucune vente n'est enregistrée et le panier est vidé.
   * Refusé pendant l'envoi d'un encaissement (le panier part avec la vente).
   */
  protected hold(): void {
    if (this.submitting() || this.resuming()) {
      return;
    }
    if (this.cart.isEmpty()) {
      this.toast.show('pos.toast.holdEmpty', {}, 'warning');
      return;
    }
    this.store();
  }

  protected closeHeld(): void {
    this.heldOpen.set(false);
    afterNextRender(() => this.heldButton()?.nativeElement.focus(), { injector: this.injector });
  }

  /**
   * Reprend un ticket (VTE-06) avec le catalogue relu ; sans réseau, celui déjà affiché. Le panier en cours est
   * d'abord mis en attente à son tour : aucune ligne n'est perdue.
   */
  protected resume(ticket: HeldTicket): void {
    const current = this.loaded();
    if (!current || this.submitting() || this.resuming()) {
      return;
    }
    this.resuming.set(true);
    this.posService
      .context()
      .pipe(
        catchError(() => of(current)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((ctx) => {
        this.resuming.set(false);
        this.context.set(ctx);
        this.restore(ticket, ctx);
      });
  }

  /** Ouvre la saisie du code promo (F6) ; un code déjà retenu est d'abord retiré par la vendeuse. */
  protected openPromoEntry(): void {
    this.toItems();
    this.cart.promoEntry.set(true);
  }

  /**
   * Fait vérifier le code par le serveur (VTE-04) pour le canal du ticket : s'il est valable, sa promotion entre
   * en concurrence avec l'automatique (la plus avantageuse). Il faut le réseau ; le serveur recalcule à l'encaissement.
   */
  protected applyPromoCode(typed: string): void {
    const code = typed.trim().toUpperCase();
    const channelIds = this.loaded()?.channelIds;
    const channelId = channelIds?.[this.cart.channel()];
    if (!code || !channelIds || !channelId) {
      return;
    }
    this.posService.checkPromoCode(code, channelId).subscribe({
      next: (promotion) => {
        this.cart.applyCode(code, toPosPromotion(promotion, channelIds));
        const gain = this.cart.isEmpty() || this.cart.appliedCode() !== null;
        this.toast.show(
          gain ? 'pos.toast.promoCodeApplied' : 'pos.toast.promoCodeNoGain',
          { code, name: promotion.name },
          gain ? 'info' : 'warning',
        );
      },
      error: (error: unknown) =>
        this.toast.show('pos.toast.promoCodeRefused', { message: errorMessage(error) }, 'warning'),
    });
  }

  /** Range le panier en cours parmi les tickets en attente, puis le vide. */
  private store(): void {
    const saved = this.held.hold(toHeldTicket(this.cart, this.loaded()?.sellers ?? [], new Date()));
    this.toast.show(
      saved ? 'pos.toast.held' : 'pos.toast.heldMemoryOnly',
      {},
      saved ? 'info' : 'warning',
    );
    this.flow.toItems();
    this.cart.clear();
  }

  /** Sans aucune ligne disponible, le ticket reste en attente et le panier en cours n'est pas touché. */
  private restore(ticket: HeldTicket, ctx: PosContextRDto): void {
    const { lines, missing } = resumableLines(ticket, ctx, this.canOffer);
    const names = missing.join(', ');
    if (!lines.length) {
      this.toast.show('pos.toast.resumeImpossible', { names }, 'warning');
      return;
    }
    if (!this.cart.isEmpty()) {
      this.store();
    }
    this.flow.toItems();
    this.cart.clear();
    this.cart.start(ctx.articles, ctx.promotions, lines, 0);
    this.cart.channel.set(ticket.channel);
    this.cart.special.set(this.canOffer ? (ticket.special ?? null) : null);
    this.cart.payment.set(ticket.payment);
    const known = ctx.sellers.some((seller) => seller.id === ticket.sellerId);
    this.cart.seller.set(known ? ticket.sellerId : null);
    this.held.remove(ticket.id);
    this.closeHeld();
    this.toast.show(
      missing.length ? 'pos.toast.resumedPartly' : 'pos.toast.resumed',
      { names },
      missing.length ? 'warning' : 'info',
    );
    if (ticket.promoCode) {
      this.applyPromoCode(ticket.promoCode);
    }
  }

  private run(action: ShortcutAction): void {
    const onItems = this.flow.step() === 'ITEMS';
    const last = onItems ? this.cart.lastArticle() : undefined;
    const handlers: Record<ShortcutAction, () => void> = {
      search: () => this.search(),
      promo: () => this.flow.step() !== 'DONE' && this.openPromoEntry(),
      hold: () => this.flow.step() !== 'DONE' && this.hold(),
      checkout: () => this.advance(),
      increase: () => (last ? this.cart.add(last) : onItems && this.search()),
      decrease: () => last && this.cart.decrement(last.id),
      back: () => this.toItems(),
    };
    handlers[action]();
  }

  /** Vente suivante ; au doigt, le curseur dans la recherche ouvrirait le clavier de l'écran pour rien. */
  protected newSale(): void {
    if (this.document.defaultView?.matchMedia?.('(pointer: coarse)').matches) {
      this.toItems();
      return;
    }
    this.search();
  }

  /** F12 : l'action principale de l'étape en cours. */
  private advance(): void {
    const step = this.flow.step();
    if (step === 'ITEMS') {
      this.toPayment();
    } else if (step === 'PAYMENT') {
      this.checkout();
    } else {
      this.newSale();
    }
  }

  /** Revient au catalogue s'il n'est pas affiché, puis met le curseur dans la recherche. */
  private search(): void {
    this.toItems();
    afterNextRender(() => this.catalog()?.focusSearch(), { injector: this.injector });
  }

  /** Le serveur recalcule la vente aux prix du moment (VTE-01) : `finishSale` garde son net et la monnaie juste. */
  private recorded(result: SubmitResult<SaleRDto>): void {
    this.submitting.set(false);
    const ctx = this.loaded();
    this.flow.finish(finishSale(result, this.cart));
    if (ctx) {
      this.context.set(afterSale(ctx, this.cart.priced()));
    }
    this.cart.clear();
  }
}
