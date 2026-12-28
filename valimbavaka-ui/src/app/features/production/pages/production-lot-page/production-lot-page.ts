import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ChevronLeft, Info, TriangleAlert } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { LotCostOffer } from '../../components/lot-cost-offer/lot-cost-offer';
import { LOT_STATUS_TONES } from '../../data-access/lot-tones';
import { ProductionService } from '../../data-access/production-service';

const MAX_REASON_LENGTH = 500;

/**
 * Détail d'un lot (PRD-05) : entrants, coût matière et coût de revient unitaire calculés par le serveur à partir des
 * entrants (coûts figés à la validation, estimés avant), marge sur le prix de vente. Les coûts sont réservés à
 * l'administrateur, qui peut aussi annuler un lot terminé par erreur (STK-07).
 */
@Component({
  selector: 'vvs-production-lot-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Icon,
    ListState,
    StatusBadge,
    LotCostOffer,
  ],
  templateUrl: './production-lot-page.html',
  styleUrl: './production-lot-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProductionLotPage {
  private readonly productionService = inject(ProductionService);
  private readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);
  private readonly authStore = inject(AuthStore);

  /** Paramètre de route `:id`. */
  readonly id = input.required<string>();

  protected readonly icons = { ChevronLeft, Info, TriangleAlert };
  protected readonly lotTones = LOT_STATUS_TONES;
  protected readonly lot = rxResource({
    params: () => this.id(),
    stream: ({ params }) => this.productionService.cost(params),
  });
  protected readonly canSeeCost = this.authStore.hasPermission('stocks.value');
  /** Reporter le coût du lot sur la fiche du produit (PRD-06). */
  protected readonly canUpdateSheet = this.authStore.hasPermission('articles.update');
  protected readonly canCancel = this.authStore.hasPermission('production.cancel');
  protected readonly maxReason = MAX_REASON_LENGTH;
  protected readonly cancelling = signal(false);
  protected readonly saving = signal(false);
  protected readonly reason = new FormControl('', {
    nonNullable: true,
    validators: [
      Validators.required,
      Validators.pattern(/\S/),
      Validators.maxLength(MAX_REASON_LENGTH),
    ],
  });
  protected readonly form = new FormGroup({ reason: this.reason });
  protected readonly numberFormat = computed(
    () => new Intl.NumberFormat(this.language.current(), { maximumFractionDigits: 3 }),
  );

  protected cancel(number: string): void {
    if (this.reason.invalid || this.saving()) {
      this.reason.markAsTouched();
      return;
    }
    this.saving.set(true);
    this.productionService
      .cancelLot(this.id(), this.reason.value.trim())
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (result) => {
          this.cancelling.set(false);
          if (!result.body) {
            this.toast.show('common.queuedSaved', {}, 'info');
            return;
          }
          this.toast.show('production.cancel.done', { number });
          this.lot.reload();
        },
        error: (error: unknown) =>
          this.toast.show(
            'production.cancel.failed',
            { number, reason: errorMessage(error) },
            'danger',
          ),
      });
  }
}
