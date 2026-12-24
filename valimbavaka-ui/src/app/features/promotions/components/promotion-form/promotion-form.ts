import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { businessToday, isoDay } from '../../../../shared/models/iso-day';
import {
  SegmentOption,
  SegmentedControl,
} from '../../../../shared/components/segmented-control/segmented-control';
import { SALE_CHANNELS } from '../../../../shared/models/commerce';
import {
  ARTICLES_SCOPE,
  PromotionArticle,
  PromotionDraft,
  PromotionKind,
  PromotionScopeOption,
} from '../../data-access/promotion-models';
import { PromotionArticlePicker } from '../promotion-article-picker/promotion-article-picker';

/** Type choisi à l'écran : « Montant » se précise ensuite (sur la commande ou sur chaque article). */
type KindChoice = 'PERCENT' | 'AMOUNT' | 'BUY_X';
type AmountKind = 'AMOUNT' | 'ITEM_AMOUNT';

const KIND_OPTIONS: readonly SegmentOption<KindChoice>[] = [
  { value: 'PERCENT', labelKey: 'promotions.kind.PERCENT' },
  { value: 'AMOUNT', labelKey: 'promotions.amount.label' },
  { value: 'BUY_X', labelKey: 'promotions.kind.BUY_X' },
];
const AMOUNT_OPTIONS: readonly SegmentOption<AmountKind>[] = [
  { value: 'AMOUNT', labelKey: 'promotions.amount.AMOUNT' },
  { value: 'ITEM_AMOUNT', labelKey: 'promotions.amount.ITEM_AMOUNT' },
];
const NAME_MAX_LENGTH = 60;
const LIMIT_MAX = 1_000_000;

/** Mêmes bornes que le serveur (`PromotionWDto`, `PromotionRules`), qui répondrait 422. */
function isAllowedValue(kind: PromotionKind, value: number | null): boolean {
  if (value === null || value <= 0 || !/^\d{1,12}(\.\d{1,2})?$/.test(String(value))) {
    return false;
  }
  switch (kind) {
    case 'PERCENT':
      return value <= 100;
    case 'AMOUNT':
    case 'ITEM_AMOUNT':
      return true;
    case 'BUY_X':
      return Number.isInteger(value) && value >= 2 && value <= 100;
  }
}

/** La fin ne précède pas le début ; au moins un canal est coché. */
function validPeriod(group: AbstractControl): ValidationErrors | null {
  const { startsOn, endsOn } = group.value as { startsOn: string; endsOn: string };
  return startsOn && endsOn && endsOn < startsOn ? { period: true } : null;
}

function someChannel(group: AbstractControl): ValidationErrors | null {
  return Object.values(group.value as Record<string, boolean>).some(Boolean)
    ? null
    : { channels: true };
}

/** Création d'une promotion (PRO-01) : un seul formulaire, la prévisualisation du statut vient des dates. */
@Component({
  selector: 'vvs-promotion-form',
  imports: [
    ReactiveFormsModule,
    TranslatePipe,
    SegmentedControl,
    PromotionArticlePicker,
    DateInput,
  ],
  templateUrl: './promotion-form.html',
  styleUrl: './promotion-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PromotionForm {
  private readonly formBuilder = inject(FormBuilder).nonNullable;

  readonly scopes = input.required<readonly PromotionScopeOption[]>();
  /** Envoi en cours : le bouton est désactivé, un double clic ne crée pas deux promotions. */
  readonly saving = input(false);
  readonly submitted = output<PromotionDraft>();
  readonly cancelled = output<void>();

  protected readonly channels = SALE_CHANNELS;
  protected readonly articlesScope = ARTICLES_SCOPE;
  protected readonly nameMaxLength = NAME_MAX_LENGTH;
  protected readonly limitMax = LIMIT_MAX;
  protected readonly kindOptions = KIND_OPTIONS;
  protected readonly amountOptions = AMOUNT_OPTIONS;
  protected readonly kindChoice = signal<KindChoice>('PERCENT');
  protected readonly amountKind = signal<AmountKind>('AMOUNT');
  protected readonly kind = computed<PromotionKind>(() =>
    this.kindChoice() === 'AMOUNT' ? this.amountKind() : this.kindChoice(),
  );
  protected readonly attempted = signal(false);
  protected readonly articles = signal<readonly PromotionArticle[]>([]);

  protected readonly form = this.formBuilder.group(
    {
      name: [
        '',
        [Validators.pattern(/\S/), Validators.required, Validators.maxLength(NAME_MAX_LENGTH)],
      ],
      value: [20],
      code: ['', [Validators.pattern(/^[A-Z0-9]{3,12}$/)]],
      scope: ['ALL'],
      startsOn: [isoDay(1), Validators.required],
      endsOn: [isoDay(31), Validators.required],
      channels: this.formBuilder.group(
        { SHOP: true, FACEBOOK: true, PHONE: false },
        { validators: someChannel },
      ),
      limit: [
        null as number | null,
        [Validators.min(1), Validators.max(LIMIT_MAX), Validators.pattern(/^\d+$/)],
      ],
    },
    { validators: validPeriod },
  );

  private readonly formValue = toSignal(this.form.valueChanges, {
    initialValue: this.form.getRawValue(),
  });
  protected readonly valueMax = computed(() => (this.kind() === 'PERCENT' ? 100 : null));
  protected readonly valueUnit = computed(() => `promotions.valueUnit.${this.kind()}`);
  /** Clé du message à afficher sous la valeur ; nulle si le serveur l'accepterait. */
  protected readonly valueError = computed(() => {
    this.formValue();
    return isAllowedValue(this.kind(), this.form.controls.value.value)
      ? null
      : `promotions.valueInvalid.${this.kind()}`;
  });
  /** Clé du message à afficher sous la période. */
  protected readonly periodError = computed(() => {
    this.formValue();
    const { startsOn, endsOn } = this.form.getRawValue();
    if (!startsOn || !endsOn) {
      return 'promotions.dateRequired';
    }
    if (this.form.hasError('period')) {
      return 'promotions.periodInvalid';
    }
    return endsOn < businessToday() ? 'promotions.periodOver' : null;
  });

  protected readonly byArticle = computed(() => this.formValue().scope === ARTICLES_SCOPE);
  protected readonly articlesMissing = computed(
    () => this.byArticle() && this.articles().length === 0,
  );

  protected submit(): void {
    if (this.saving()) {
      return;
    }
    this.attempted.set(true);
    if (this.form.invalid || this.valueError() || this.periodError() || this.articlesMissing()) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    this.submitted.emit({
      name: raw.name.trim(),
      kind: this.kind(),
      value: raw.value,
      code: raw.code || null,
      scope: raw.scope,
      articleIds: this.byArticle() ? this.articles().map(({ id }) => id) : [],
      startsOn: raw.startsOn,
      endsOn: raw.endsOn,
      channels: this.channels.filter((channel) => raw.channels[channel]),
      limit: raw.limit,
    });
  }

  protected reset(): void {
    this.form.reset();
    this.kindChoice.set('PERCENT');
    this.amountKind.set('AMOUNT');
    this.articles.set([]);
    this.attempted.set(false);
    this.cancelled.emit();
  }
}
