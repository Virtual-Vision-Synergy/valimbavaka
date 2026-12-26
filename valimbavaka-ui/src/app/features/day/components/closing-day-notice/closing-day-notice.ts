import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { TriangleAlert } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { dayLabel } from '../../data-access/day-label';

/**
 * Journée passée (JR-06) : signale celle que personne n'a clôturée, dit quelle journée est affichée et ramène à
 * aujourd'hui. Une journée plus ancienne à clôturer d'abord (JR-15) passe avant tout le reste. Rien ne s'affiche pour
 * aujourd'hui quand toutes les journées passées sont clôturées.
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
  /** Journée passée affichée ; `null` quand l'écran montre aujourd'hui. */
  readonly day = input.required<string | null>();
  readonly forgottenDate = input.required<string | null>();
  /** Journée plus ancienne sans laquelle celle affichée ne peut pas être clôturée ; `null` si aucune. */
  readonly blockedBy = input<string | null>(null);
  /** La journée affichée est encore ouverte : reste à la clôturer, sinon on la consulte. */
  readonly open = input(false);
  readonly disabled = input(false);
  /** Journée à afficher ; `null` pour aujourd'hui. */
  readonly dayChange = output<string | null>();

  /** Où mène le bouton. */
  protected readonly target = computed(
    () => this.blockedBy() ?? (this.day() ? null : this.forgottenDate()),
  );
  protected readonly messageKey = computed(() => {
    if (this.blockedBy()) {
      return 'day.close.forgotten.blocked';
    }
    if (!this.day()) {
      return 'day.close.forgotten.notice';
    }
    return this.open() ? 'day.close.forgotten.shown' : 'day.close.forgotten.past';
  });
  protected readonly date = computed(() =>
    dayLabel(this.blockedBy() ?? this.day() ?? this.forgottenDate(), this.language.current()),
  );
}
