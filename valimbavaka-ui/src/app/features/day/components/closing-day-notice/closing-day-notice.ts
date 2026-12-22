import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { TriangleAlert } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { dayLabel } from '../../data-access/day-label';

/**
 * Journée passée que personne n'a clôturée (JR-06) : la signale, permet de la clôturer, puis de revenir à celle
 * d'aujourd'hui. Rien ne s'affiche quand toutes les journées passées sont clôturées.
 */
@Component({
  selector: 'vvs-closing-day-notice',
  imports: [TranslatePipe, Icon],
  templateUrl: './closing-day-notice.html',
  styleUrl: './closing-day-notice.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingDayNotice {
  private readonly language = inject(LanguageService);

  protected readonly icons = { TriangleAlert };
  /** Journée oubliée affichée ; `null` quand l'écran montre aujourd'hui. */
  readonly day = input.required<string | null>();
  readonly forgottenDate = input.required<string | null>();
  readonly disabled = input(false);
  /** Journée à afficher ; `null` pour aujourd'hui. */
  readonly dayChange = output<string | null>();

  protected readonly date = computed(() =>
    dayLabel(this.day() ?? this.forgottenDate(), this.language.current()),
  );
}
