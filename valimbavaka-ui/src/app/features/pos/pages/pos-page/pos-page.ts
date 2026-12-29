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
  OnDestroy,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Observable, catchError, of, tap } from 'rxjs';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { HeldTicket, HeldTicketStore } from '../../../../shared/data-access/held-ticket-store';
import { PosCatalog } from '../../components/pos-catalog/pos-catalog';
import { PosCheck } from '../../components/pos-check/pos-check';
import { PosHeldDialog } from '../../components/pos-held-dialog/pos-held-dialog';
import { PosPayment } from '../../components/pos-payment/pos-payment';
import { PosRecovered } from '../../components/pos-recovered/pos-recovered';
import { PosTicket } from '../../components/pos-ticket/pos-ticket';
import { afterSale, finishSale, saleSummary, saleToRecord } from '../../data-access/finished-sale';
import { restoreChoices, resumableLines, toHeldTicket } from '../../data-access/held-ticket';
import { PosCart } from '../../data-access/pos-cart';
import { PosFlow } from '../../data-access/pos-flow';
import { toPosPromotion } from '../../data-access/pos-mapping';
import { PosArticleRDto, PosContextRDto, SaleRDto } from '../../data-access/pos-models';
import { PosService } from '../../data-access/pos-service';
import { ShortcutAction, shortcutAction } from '../../data-access/pos-shortcuts';

/**
 * Poste de caisse (VTE-02 à VTE-06) en un seul formulaire (VTE-15) : articles, ticket et paiement ensemble, puis une
 * fenêtre de vérification avant d'enregistrer. L'écran s'adapte au pointeur (pavé numérique et cibles 44 px au
 * doigt, raccourcis F2/F6/F8/F12 et Échap au clavier).
 */
@Component({
  selector: 'vvs-pos-page',
  imports: [
    TranslatePipe,
    PageHeader,
    ListState,
    PosCatalog,
    PosCheck,
    PosHeldDialog,
    PosPayment,
    PosRecovered,
    PosTicket,
  ],
  providers: [PosCart, PosFlow],
  templateUrl: './pos-page.html',
  styleUrl: './pos-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown)': 'onKeydown($event)', '(window:pagehide)': 'keepTicket()' },
})
export class PosPage implements OnDestroy {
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
  private readonly ticket = viewChild(PosTicket);
  private readonly payment = viewChild(PosPayment);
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
    const useless = action === 'back' && this.flow.step() !== 'CHECK';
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

  /** « Encaisser » : ouvre la vérification (VTE-15), ou amène à ce qui manque encore. */
  protected verify(): void {
    if (this.submitting() || this.resuming()) {
      return;
    }
    if (this.cart.isEmpty()) {
      this.toast.show('pos.toast.ticketEmpty', {}, 'warning');
    } else if (!this.cart.readyToPay()) {
      this.toast.show('pos.toast.sellerRequired', {}, 'warning');
      this.ticket()?.focusSeller();
    } else if (!this.cart.canCheckout()) {
      this.payment()?.focusReceived();
    } else {
      this.cart.promoEntry.set(false);
      this.flow.toCheck();
    }
  }

  /** Ferme la fenêtre : corriger le formulaire, qui n'a pas changé, ou passer à la vente suivante. */
  protected dismiss(): void {
    if (this.flow.step() === 'DONE') {
      this.newSale();
    } else if (!this.submitting()) {
      this.backToForm();
    }
  }

  private backToForm(): void {
    this.flow.toForm();
    afterNextRender(() => this.payment()?.focusPay(), { injector: this.injector });
  }

  /** Enregistre la vente (VTE-01) : canal, vendeuse, règlement et lignes ; le serveur fixe prix et numéro. */
  private checkout(): void {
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
    const sale = saleToRecord(this.cart, channelId, sellerId);
    this.posService.record(sale, saleSummary(this.cart)).subscribe({
      next: (result) => this.recorded(result),
      error: (error: unknown) => {
        this.submitting.set(false);
        this.backToForm();
        this.flow.refuse(errorMessage(error));
        this.refreshCatalog();
      },
    });
  }

  /** Après un refus ou une vente retrouvée (VTE-16), relit prix et stock : la vendeuse voit ce qui manque. */
  protected refreshCatalog(): void {
    this.readContext(EMPTY).subscribe((ctx) => {
      this.context.set(ctx);
      this.cart.refresh(ctx.articles);
    });
  }

  /** Catalogue relu au serveur, ou `fallback` si la lecture échoue. */
  private readContext(fallback: Observable<PosContextRDto>): Observable<PosContextRDto> {
    return this.posService.context().pipe(
      catchError(() => fallback),
      takeUntilDestroyed(this.destroyRef),
    );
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

  ngOnDestroy(): void {
    this.keepTicket();
  }

  /**
   * Quitter la caisse ou recharger la page garde le ticket commencé parmi les tickets en attente (VTE-19) ; pendant
   * l'envoi d'une vente, rien n'est gardé, pour ne pas la vendre deux fois.
   */
  protected keepTicket(): void {
    if (!this.cart.isEmpty() && !this.submitting()) {
      this.store('pos.toast.heldOnLeave');
    }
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
    this.readContext(of(current)).subscribe((ctx) => {
      this.resuming.set(false);
      this.context.set(ctx);
      this.restore(ticket, ctx);
    });
  }

  /** Ouvre la saisie du code promo (F6) ; un code déjà retenu est d'abord retiré par la vendeuse. */
  protected openPromoEntry(): void {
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
  private store(message = 'pos.toast.held'): void {
    const saved = this.held.hold(toHeldTicket(this.cart, this.loaded()?.sellers ?? [], new Date()));
    this.toast.show(saved ? message : 'pos.toast.heldMemoryOnly', {}, saved ? 'info' : 'warning');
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
    this.cart.clear();
    this.cart.start(ctx.articles, ctx.promotions, lines, 0);
    restoreChoices(this.cart, ticket, ctx.sellers, this.canOffer);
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
    // Fenêtre ouverte : le ticket à relire ne change plus.
    if (this.flow.step() !== 'FORM' && action !== 'checkout' && action !== 'back') {
      return;
    }
    const last = this.cart.lastArticle();
    const handlers: Record<ShortcutAction, () => void> = {
      search: () => this.search(),
      promo: () => this.openPromoEntry(),
      hold: () => this.hold(),
      checkout: () => this.advance(),
      increase: () => (last ? this.cart.add(last) : this.search()),
      decrease: () => last && this.cart.decrement(last.id),
      back: () => this.dismiss(),
    };
    handlers[action]();
  }

  /** Vente suivante ; au doigt, le curseur dans la recherche ouvrirait le clavier de l'écran pour rien. */
  private newSale(): void {
    this.flow.toForm();
    if (!this.document.defaultView?.matchMedia?.('(pointer: coarse)').matches) {
      this.search();
    }
  }

  /** F12 et le bouton principal : vérifier, enregistrer, puis vente suivante. */
  protected advance(): void {
    const step = this.flow.step();
    if (step === 'FORM') {
      this.verify();
    } else if (step === 'CHECK') {
      this.checkout();
    } else {
      this.newSale();
    }
  }

  private search(): void {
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
