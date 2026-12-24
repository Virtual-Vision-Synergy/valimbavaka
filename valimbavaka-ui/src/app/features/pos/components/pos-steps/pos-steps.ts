import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Check } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { PosStep } from '../../data-access/finished-sale';

const STEPS: readonly PosStep[] = ['ITEMS', 'PAYMENT', 'DONE'];

/** Où en est la vente (VTE-11) : articles, paiement, terminé. Sur une ligne, pour laisser la hauteur aux articles. */
@Component({
  selector: 'vvs-pos-steps',
  imports: [TranslatePipe, Icon],
  templateUrl: './pos-steps.html',
  styleUrl: './pos-steps.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosSteps {
  protected readonly icons = { Check };
  readonly step = input.required<PosStep>();
  protected readonly items = computed(() => {
    const current = STEPS.indexOf(this.step());
    return STEPS.map((step, index) => ({
      step,
      number: index + 1,
      current: index === current,
      done: index < current || this.step() === 'DONE',
    }));
  });
}
