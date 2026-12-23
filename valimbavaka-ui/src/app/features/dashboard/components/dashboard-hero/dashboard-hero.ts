import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Lock, PackagePlus, Store, Truck } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { HasPermissionDirective } from '../../../../core/auth/has-permission-directive';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DashboardOverviewRDto } from '../../data-access/dashboard-models';
import { clockTime } from '../../data-access/day-steps';

/**
 * Bandeau d'accueil : salutation selon l'heure et raccourcis autorisés par le rôle ; pour l'administrateur
 * (`cockpit`), l'ouverture réelle de la journée et l'avancement du mois vers l'objectif des vendeuses.
 */
@Component({
  selector: 'vvs-dashboard-hero',
  imports: [RouterLink, TranslatePipe, AriaryPipe, HasPermissionDirective, Icon],
  templateUrl: './dashboard-hero.html',
  styleUrl: './dashboard-hero.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardHero {
  protected readonly icons = { Lock, PackagePlus, Store, Truck };
  private readonly language = inject(LanguageService);

  /** Date du jour (`yyyy-MM-dd`). */
  readonly date = input.required<string>();
  readonly firstName = input.required<string>();
  /** Faux pour un rôle sans `reports.read` : salutation et raccourcis seulement. */
  readonly cockpit = input(false);
  /** Absent tant que la lecture charge. */
  readonly overview = input<DashboardOverviewRDto>();
  readonly failed = input(false);
  /** Heure courante (0-23), injectable pour les tests. */
  readonly hour = input(new Date().getHours());
  readonly retry = output();

  protected readonly greetingKey = computed(() => {
    const hour = this.hour();
    // Avant 5 h on est encore « le soir » pour une équipe qui clôture tard.
    if (hour >= 5 && hour < 12) {
      return 'dashboard.hero.morning';
    }
    return hour >= 5 && hour < 18 ? 'dashboard.hero.afternoon' : 'dashboard.hero.evening';
  });
  protected readonly longDate = computed(() =>
    new Intl.DateTimeFormat(this.language.current(), {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(new Date(`${this.date()}T12:00:00`)),
  );
  /** Phrase d'état de la journée : non ouverte, ouverte (à quelle heure, par qui) ou clôturée. */
  protected readonly lead = computed(() => {
    const day = this.overview()?.day;
    if (!day?.openedAt) {
      return { key: 'dashboard.hero.notOpened', params: {} };
    }
    if (day.closedAt) {
      return { key: 'dashboard.hero.closed', params: { time: clockTime(day.closedAt) } };
    }
    return {
      key: day.openedByName ? 'dashboard.hero.lead' : 'dashboard.hero.leadAnonymous',
      params: { time: clockTime(day.openedAt), name: day.openedByName ?? '' },
    };
  });
  protected readonly updatedAt = computed(() => {
    const overview = this.overview();
    return overview ? clockTime(overview.generatedAt) : undefined;
  });
  /** Avancement en % (peut dépasser 100) ; nul sans objectif. */
  protected readonly progress = computed(() => {
    const month = this.overview()?.month;
    return month?.target ? Math.max(0, Math.round((month.revenue / month.target) * 100)) : null;
  });
  protected readonly fill = computed(() => Math.min(100, this.progress() ?? 0));
}
