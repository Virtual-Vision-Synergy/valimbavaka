import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { Check } from 'lucide';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { OutboxStore } from '../../../../core/offline/outbox-store';
import { Icon } from '../../../../shared/components/icon/icon';
import { ClosingChecklistRDto } from '../../data-access/closing-cash-models';

export type ChecklistAction = 'shootings' | 'showGaps' | 'showCash';

interface CheckItem {
  readonly id: string;
  readonly ok: boolean;
  /** Vrai pour une condition du verrouillage ; les autres points ne sont que des avertissements. */
  readonly blocking: boolean;
  readonly valueKey: string;
  readonly params: Readonly<Record<string, number>>;
  readonly action: ChecklistAction | null;
  /** Écran où régler le point, quand ce n'est pas celui de la clôture. */
  readonly link: string | null;
}

type CheckValue = Partial<Pick<CheckItem, 'params' | 'action' | 'blocking' | 'link'>> &
  Pick<CheckItem, 'valueKey'>;

const ALL_DONE: CheckValue = { valueKey: 'day.close.check.allDone' };
const UNKNOWN: CheckValue = { valueKey: 'day.close.check.unknown' };

function check(id: string, ok: boolean, value: CheckValue): CheckItem {
  return { id, ok, blocking: false, params: {}, action: null, link: null, ...value };
}

/**
 * Points à vérifier avant de verrouiller (JR-06). Les motifs d'écart et les espèces comptées conditionnent le
 * verrouillage, comme les saisies de ce poste que le serveur n'a pas enregistrées, quel que soit leur compte
 * (SYS-17) ; livraisons, tickets en attente sur ce poste et shootings en retard restent des avertissements.
 */
@Component({
  selector: 'vvs-closing-checklist',
  imports: [RouterLink, TranslatePipe, Icon],
  templateUrl: './closing-checklist.html',
  styleUrl: './closing-checklist.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingChecklist {
  private readonly outbox = inject(OutboxStore);

  protected readonly icons = { Check };
  /** Valeurs du serveur ; `null` tant qu'elles ne sont pas lues (affichées « — »). */
  readonly checklist = input.required<ClosingChecklistRDto | null>();
  readonly heldTickets = input.required<number>();
  readonly missingReasons = input.required<number>();
  readonly missingCash = input.required<number>();
  readonly locked = input(false);
  readonly action = output<ChecklistAction>();

  protected readonly items = computed<readonly CheckItem[]>(() => {
    const held = this.heldTickets();
    return [
      this.deliveries(),
      check('tickets', held === 0, {
        valueKey: 'day.close.check.ticketsValue',
        params: { count: held },
      }),
      this.shootings(),
      this.unrecorded(),
      this.condition('reasons', this.missingReasons(), 'showGaps'),
      this.condition('cash', this.missingCash(), 'showCash'),
    ];
  });

  /** Un autre onglet du poste a pu ajouter des saisies : le stockage est relu à l'ouverture. */
  constructor() {
    void this.outbox.reload();
  }

  private deliveries(): CheckItem {
    const data = this.checklist();
    if (!data) {
      return check('deliveries', false, UNKNOWN);
    }
    return check('deliveries', data.deliveriesDone === data.deliveriesTotal, {
      valueKey: 'day.close.check.deliveriesValue',
      params: { done: data.deliveriesDone, total: data.deliveriesTotal },
    });
  }

  private shootings(): CheckItem {
    const data = this.checklist();
    if (!data) {
      return check('shootings', false, UNKNOWN);
    }
    return data.lateShootings
      ? check('shootings', false, {
          valueKey: 'day.close.check.shootingsLate',
          params: { count: data.lateShootings },
          action: 'shootings',
        })
      : check('shootings', true, ALL_DONE);
  }

  private unrecorded(): CheckItem {
    const count = this.outbox.unrecordedCount();
    return count
      ? check('unrecorded', false, {
          valueKey: 'day.close.check.unrecordedValue',
          params: { count },
          link: '/synchronisation',
          blocking: true,
        })
      : check('unrecorded', true, ALL_DONE);
  }

  private condition(id: string, missing: number, action: ChecklistAction): CheckItem {
    return missing
      ? check(id, false, {
          valueKey: 'day.close.check.missing',
          params: { count: missing },
          action,
          blocking: true,
        })
      : check(id, true, ALL_DONE);
  }
}
