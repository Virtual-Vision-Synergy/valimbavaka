import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  linkedSignal,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, of, tap } from 'rxjs';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { HeldTicket, HeldTicketStore } from '../../../../shared/data-access/held-ticket-store';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { PosCatalog } from '../../components/pos-catalog/pos-catalog';
import { PosHeldDialog } from '../../components/pos-held-dialog/pos-held-dialog';
import { PosTicket } from '../../components/pos-ticket/pos-ticket';
import { resumableLines, toHeldTicket } from '../../data-access/held-ticket';
import { PosCart } from '../../data-access/pos-cart';
import {
  toPosPromotion,
  toSaleWDto,
  withOtherPayments,
  withPromoCode,
} from '../../data-access/pos-mapping';
import { PosArticleRDto, PosContextRDto, SaleRDto } from '../../data-access/pos-models';
import { PosService } from '../../data-access/pos-service';
import { ShortcutAction, shortcutAction } from '../../data-access/pos-shortcuts';

/**
 * Poste de caisse (VTE-02 à VTE-06), desktop et tablette : un seul écran qui s'adapte au pointeur
 * (pavé numérique et cibles 44 px au doigt, raccourcis F2/F6/F8/F12 au clavier).
 */
@Component({
  selector: 'vvs-pos-page',
  imports: [TranslatePipe, PageHeader, ListState, PosCatalog, PosHeldDialog, PosTicket],
  providers: [PosCart],
  templateUrl: './pos-page.html',
  styleUrl: './pos-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown)': 'onKeydown($event)' },
})
export class PosPage {
  private readonly posService = inject(PosService);
  private readonly toast = inject(ToastService);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);
  private readonly canOffer = inject(AuthStore).hasPermission('sales.offer');
  /** Tickets en attente de ce poste (VTE-06), partagés avec la clôture du jour. */
  protected readonly held = inject(HeldTicketStore);
  protected readonly cart = inject(PosCart);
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
  protected readonly ticketNumber = linkedSignal(() => this.loaded()?.ticketNumber ?? 0);
  protected readonly heldOpen = signal(false);
  /** Vente que le serveur vient d'enregistrer (reçu à remettre) ; aucune si elle attend le réseau. */
  protected readonly lastSale = signal<SaleRDto | null>(null);
  /** Vrai pendant la relecture du catalogue qui précède une reprise. */
  protected readonly resuming = signal(false);
  /** Vrai pendant l'envoi : un second F12 n'enregistre pas la vente deux fois. */
  protected readonly submitting = this.cart.locked;

  protected onKeydown(event: KeyboardEvent): void {
    const action = shortcutAction(event);
    if (!action || !this.loaded() || this.heldOpen()) {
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

  /** Enregistre la vente (VTE-01) : canal, vendeuse, règlement et lignes ; le serveur fixe prix et numéro. */
  protected checkout(): void {
    const sellerId = this.cart.seller();
    const channelId = this.loaded()?.channelIds[this.cart.channel()];
    if (this.submitting() || this.resuming()) {
      return;
    }
    if (!sellerId || !channelId || !this.cart.canCheckout()) {
      this.toast.show(
        sellerId ? 'pos.toast.cannotCheckout' : 'pos.toast.sellerRequired',
        {},
        'warning',
      );
      return;
    }
    this.submitting.set(true);
    const sold = toSaleWDto(channelId, sellerId, this.cart.payment(), this.cart.priced());
    const paid = withOtherPayments(sold, this.cart.otherPayments());
    const body = withPromoCode(paid, this.cart.appliedCode());
    const displayedTotal = this.cart.total();
    this.posService.record(body).subscribe({
      next: (result) => this.recorded(result, displayedTotal),
      error: (error: unknown) => {
        this.submitting.set(false);
        this.toast.show('pos.toast.failed', { message: errorMessage(error) }, 'danger');
      },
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
    const sellers = this.loaded()?.sellers ?? [];
    const saved = this.held.hold(toHeldTicket(this.cart, sellers, new Date()));
    this.toast.show(
      saved ? 'pos.toast.held' : 'pos.toast.heldMemoryOnly',
      {},
      saved ? 'info' : 'warning',
    );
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
    this.cart.channel.set(ticket.channel);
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
    const last = this.cart.lastArticle();
    const handlers: Record<ShortcutAction, () => void> = {
      search: () => this.catalog()?.focusSearch(),
      promo: () => this.openPromoEntry(),
      hold: () => this.hold(),
      checkout: () => this.checkout(),
      increase: () => (last ? this.cart.add(last) : this.catalog()?.focusSearch()),
      decrease: () => last && this.cart.decrement(last.id),
    };
    handlers[action]();
  }

  /**
   * Le serveur recalcule la vente avec les prix du moment (VTE-01) : si son net diffère du net affiché
   * (prix modifié depuis l'ouverture du poste), la caissière est avertie pour ajuster le rendu (VTE-02).
   */
  private recorded(result: SubmitResult<SaleRDto>, displayedTotal: number): void {
    this.submitting.set(false);
    const sale = result.body;
    this.lastSale.set(result.queued ? null : (sale ?? null));
    if (result.queued || !sale) {
      this.toast.show('common.queuedSaved', {}, 'info');
    } else if (sale.total !== displayedTotal) {
      this.toast.show(
        'pos.toast.totalAdjusted',
        {
          ticket: sale.number,
          amount: formatAriary(sale.total),
          displayed: formatAriary(displayedTotal),
        },
        'warning',
      );
    } else {
      this.toast.show('pos.toast.paid', { ticket: sale.number, amount: formatAriary(sale.total) });
    }
    this.ticketNumber.update((number) => number + 1);
    this.cart.clear();
  }
}
