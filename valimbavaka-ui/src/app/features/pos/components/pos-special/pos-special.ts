import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import {
  SegmentOption,
  SegmentedControl,
} from '../../../../shared/components/segmented-control/segmented-control';
import { SpecialDiscount } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { specialAmount } from '../../data-access/pos-pricing';

type Kind = SpecialDiscount['kind'];

const KINDS: readonly SegmentOption<Kind>[] = [
  { value: 'PERCENT', labelKey: 'pos.special.PERCENT' },
  { value: 'AMOUNT', labelKey: 'pos.special.AMOUNT' },
];

/**
 * Remise spéciale du ticket (VTE-14), affichée au seul administrateur : un pourcentage du net ou un montant, avec le
 * net obtenu pendant la saisie. Elle s'ajoute à la promotion ; le serveur décide.
 */
@Component({
  selector: 'vvs-pos-special',
  imports: [TranslatePipe, AriaryPipe, SegmentedControl],
  templateUrl: './pos-special.html',
  styleUrl: './pos-special.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosSpecial {
  protected readonly cart = inject(PosCart);
  protected readonly kinds = KINDS;
  protected readonly entering = signal(false);
  protected readonly kind = signal<Kind>('PERCENT');
  protected readonly typed = signal(0);
  /** Ce que la saisie retirerait ; 0 si elle ne laisse rien à payer. */
  protected readonly preview = computed(() =>
    specialAmount(this.cart.totalBeforeSpecial(), { kind: this.kind(), value: this.typed() }),
  );
  protected readonly tooHigh = computed(() => this.typed() > 0 && this.preview() === 0);
  private readonly field = viewChild<ElementRef<HTMLInputElement>>('field');

  constructor() {
    effect(() => {
      const field = this.field()?.nativeElement;
      field?.focus();
      // La barre du bas couvre la fin du ticket : la saisie et son résultat remontent au milieu de l'écran.
      field?.form?.scrollIntoView?.({ block: 'center' });
    });
  }

  protected type(field: HTMLInputElement): void {
    const digits = field.value.replace(/\D/g, '');
    field.value = digits;
    this.typed.set(Number(digits));
  }

  protected apply(event: Event): void {
    event.preventDefault();
    if (this.preview() > 0) {
      this.cart.special.set({ kind: this.kind(), value: this.typed() });
      this.close();
    }
  }

  protected close(): void {
    this.entering.set(false);
    this.typed.set(0);
  }
}
