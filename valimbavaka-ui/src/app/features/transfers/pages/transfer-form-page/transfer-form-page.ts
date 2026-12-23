import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormArray,
  FormBuilder,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable, finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { StockLocationRDto } from '../../../referential/data-access/referential-models';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { StockRDto } from '../../../stocks/data-access/stock-models';
import { StockService } from '../../../stocks/data-access/stock-service';
import { TransferRDto, TransferWDto } from '../../data-access/transfer-models';
import { TransferService } from '../../data-access/transfer-service';

/** Mêmes bornes que le serveur (`TransferWDto`, `StockReturnWDto`). */
export const MAX_TRANSFER_LINES = 100;
const MAX_NOTE_LENGTH = 500;
/** 9 chiffres et 3 décimales au maximum (`@Digits(integer = 9, fraction = 3)`), virgule ou point. */
const QUANTITY_PATTERN = /^\d{1,9}([.,]\d{1,3})?$/;

/** Saisie demandée par la route (`data.kind`) : retour de stock par défaut, ou transfert manuel. */
export type TransferFormKind = 'RETURN' | 'MANUAL';

interface FormSettings {
  /** Préfixe des textes propres à la saisie. */
  readonly keys: string;
  /** Emplacements proposés à l'ouverture (codes du référentiel). */
  readonly from: string;
  readonly to: string;
}

const SETTINGS: Readonly<Record<TransferFormKind, FormSettings>> = {
  RETURN: { keys: 'transfers.return', from: 'STORE', to: 'WAREHOUSE' },
  MANUAL: { keys: 'transfers.create', from: 'WAREHOUSE', to: 'STORE' },
};

type ReturnLineForm = FormGroup<{
  articleId: FormControl<string>;
  quantity: FormControl<string>;
}>;

/** Article proposé : stock disponible à l'emplacement d'origine. */
export interface ReturnableArticle {
  readonly articleId: string;
  readonly code: string;
  readonly name: string;
  readonly available: number;
}

/** Quantité saisie (« 2,5 » ou « 2.5 ») convertie en nombre. */
export function toQuantity(value: string): number {
  return Number(value.trim().replace(',', '.'));
}

/** Quantité strictement positive, au format du serveur ; le champ vide relève de `required`. */
function quantityValidator(control: AbstractControl<string>): ValidationErrors | null {
  const value = control.value.trim();
  if (!value) {
    return null;
  }
  return QUANTITY_PATTERN.test(value) && toQuantity(value) > 0 ? null : { quantity: true };
}

/** Origine et destination différentes, comme le serveur l'exige. */
function distinctRoute(group: AbstractControl): ValidationErrors | null {
  const from = group.get('fromLocationId')?.value as string;
  const to = group.get('toLocationId')?.value as string;
  return from && from === to ? { sameLocation: true } : null;
}

/**
 * Saisie d'un transfert de stock : retour des articles non écoulés (TRF-03, statut dédié `RETURN`, de la boutique vers
 * l'entrepôt par défaut) ou transfert manuel de l'administrateur (de l'entrepôt vers la boutique par défaut). Le
 * serveur déplace le stock et refuse un stock insuffisant.
 */
@Component({
  selector: 'vvs-transfer-form-page',
  imports: [ReactiveFormsModule, RouterLink, TranslatePipe],
  templateUrl: './transfer-form-page.html',
  styleUrl: './transfer-form-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TransferFormPage {
  private readonly transferService = inject(TransferService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(FormBuilder).nonNullable;

  private readonly auth = inject(AuthStore);
  /** La vendeuse n'a pas l'historique des transferts : elle revient aux stocks. */
  protected readonly backLink = this.auth.hasPermission('transfers.read')
    ? '/transfers'
    : '/stocks';
  private readonly kind =
    (inject(ActivatedRoute).snapshot.data['kind'] as TransferFormKind | undefined) ?? 'RETURN';
  protected readonly keys = SETTINGS[this.kind].keys;
  protected readonly maxLines = MAX_TRANSFER_LINES;
  protected readonly locations = signal<readonly StockLocationRDto[]>([]);
  /** Renvoyer du stock à l'entrepôt est réservé à l'administrateur (TRF-03) ; le serveur décide. */
  protected readonly destinations = computed(() =>
    this.auth.hasPermission('transfers.return')
      ? this.locations()
      : this.locations().filter((location) => location.code !== 'WAREHOUSE'),
  );
  private readonly stocks = signal<readonly StockRDto[]>([]);
  protected readonly isSaving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.group(
    {
      fromLocationId: ['', Validators.required],
      toLocationId: ['', Validators.required],
      lines: this.fb.array([this.newLine()]),
      note: ['', Validators.maxLength(MAX_NOTE_LENGTH)],
    },
    { validators: distinctRoute },
  );

  private readonly fromLocationId = toSignal(this.form.controls.fromLocationId.valueChanges, {
    initialValue: '',
  });

  /** Articles ayant du stock à l'origine choisie, avec la quantité disponible. */
  protected readonly articles = computed<readonly ReturnableArticle[]>(() => {
    const from = this.fromLocationId();
    return this.stocks()
      .map((stock) => ({
        articleId: stock.articleId,
        code: stock.code,
        name: stock.name,
        available: stock.locations.find((item) => item.locationId === from)?.quantity ?? 0,
      }))
      .filter((article) => article.available > 0);
  });

  constructor() {
    effect(() => this.dropUnavailable(this.articles()));
    inject(ReferentialService)
      .listStockLocations()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (locations) => this.useLocations(locations),
        error: (error: unknown) => this.errorMessage.set(errorMessage(error)),
      });
    inject(StockService)
      .quantities()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (stocks) => this.stocks.set(stocks),
        error: (error: unknown) => this.errorMessage.set(errorMessage(error)),
      });
  }

  protected get lines(): FormArray<ReturnLineForm> {
    return this.form.controls.lines;
  }

  /** Stock disponible à l'origine pour l'article de la ligne, ou null si aucun article n'est choisi. */
  protected available(index: number): number | null {
    const articleId = this.lines.at(index).controls.articleId.value;
    return this.articles().find((article) => article.articleId === articleId)?.available ?? null;
  }

  /** Quantité au-delà du stock affiché : simple alerte, le serveur a le dernier mot (409). */
  protected exceedsStock(index: number): boolean {
    const available = this.available(index);
    const { quantity } = this.lines.at(index).controls;
    return available !== null && quantity.valid && toQuantity(quantity.value) > available;
  }

  protected addLine(): void {
    if (this.lines.length < MAX_TRANSFER_LINES) {
      this.lines.push(this.newLine());
    }
  }

  protected removeLine(index: number): void {
    if (this.lines.length > 1) {
      this.lines.removeAt(index);
    }
  }

  protected save(): void {
    if (this.isSaving()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSaving.set(true);
    this.errorMessage.set(null);
    this.send(this.body())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isSaving.set(false)),
      )
      .subscribe({
        next: (result) => {
          if (result.queued) {
            this.toast.show('common.queuedSaved', {}, 'info');
          } else if (result.body) {
            this.toast.show(`${this.keys}.saved`, { number: result.body.number });
          }
          void this.router.navigate([this.backLink]);
        },
        error: (error: unknown) => this.errorMessage.set(errorMessage(error)),
      });
  }

  private send(body: TransferWDto): Observable<SubmitResult<TransferRDto>> {
    return this.kind === 'MANUAL'
      ? this.transferService.create(body)
      : this.transferService.recordReturn(body);
  }

  /** L'origine a changé : un article sans stock au nouvel emplacement n'est plus proposé, la ligne est à refaire. */
  private dropUnavailable(articles: readonly ReturnableArticle[]): void {
    for (const line of this.lines.controls) {
      const chosen = line.controls.articleId;
      if (chosen.value && !articles.some((article) => article.articleId === chosen.value)) {
        chosen.setValue('');
      }
    }
  }

  private body(): TransferWDto {
    const value = this.form.getRawValue();
    return {
      fromLocationId: value.fromLocationId,
      toLocationId: value.toLocationId,
      lines: value.lines.map((line) => ({
        articleId: line.articleId,
        quantity: toQuantity(line.quantity),
      })),
      note: value.note.trim() || null,
    };
  }

  private useLocations(locations: readonly StockLocationRDto[]): void {
    this.locations.set(locations);
    const idOf = (code: string) => locations.find((location) => location.code === code)?.id ?? '';
    this.form.patchValue({
      fromLocationId: this.form.controls.fromLocationId.value || idOf(SETTINGS[this.kind].from),
      toLocationId: this.form.controls.toLocationId.value || idOf(SETTINGS[this.kind].to),
    });
  }

  private newLine(): ReturnLineForm {
    return this.fb.group({
      articleId: ['', Validators.required],
      quantity: ['', [Validators.required, quantityValidator]],
    });
  }
}
