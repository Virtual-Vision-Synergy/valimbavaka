import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface ChartBar {
  /** Libellé unique, lu dans le tableau accessible et affiché sous la barre si `axisLabel` est absent. */
  readonly label: string;
  /** Libellé court sous la barre ; vide = aucun (barres trop serrées pour les nommer toutes). */
  readonly axisLabel?: string;
  readonly value: number;
  /** Valeur affichée au-dessus de la barre et dans le tableau accessible. */
  readonly display: string;
  readonly highlight?: boolean;
  /** Infobulle affichée au survol de la colonne (valeur exacte) ; absente = pas d'infobulle. */
  readonly tooltip?: string;
}

export interface ChartTick {
  readonly value: number;
  readonly label: string;
}

/**
 * Histogramme léger en HTML/CSS (aucune librairie) : le graphique est décoratif pour les lecteurs
 * d'écran, qui lisent à la place un tableau de données équivalent (WCAG 1.1.1).
 */
@Component({
  selector: 'vvs-bar-chart',
  templateUrl: './bar-chart.html',
  styleUrl: './bar-chart.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BarChart {
  readonly caption = input.required<string>();
  readonly bars = input.required<readonly ChartBar[]>();
  /** Graduations de l'axe vertical, déjà formatées (ex. « 2 M ») ; la plus haute et la plus basse fixent l'échelle. */
  readonly ticks = input.required<readonly ChartTick[]>();

  /** Barres serrées, sans valeur au-dessus : elle reste dans l'infobulle et dans le tableau accessible. */
  readonly dense = input(false);

  /** De 0 (ou de la graduation négative la plus basse) à la plus haute. */
  private readonly scale = computed(() => {
    const values = this.ticks().map((tick) => tick.value);
    const min = Math.min(...values, 0);
    return { min, max: Math.max(...values, min < 0 ? 0 : 1) };
  });

  /** Position d'une valeur sur l'axe, en % depuis le bas. */
  protected position(value: number): number {
    const { min, max } = this.scale();
    return ((value - min) / (max - min)) * 100;
  }

  /** Une barre part de la ligne de 0, vers le haut, ou vers le bas pour une valeur négative. */
  protected bottom(value: number): number {
    return this.position(Math.min(value, 0));
  }

  protected height(value: number): number {
    return this.position(Math.abs(value)) - this.position(0);
  }
}
