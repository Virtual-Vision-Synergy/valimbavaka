import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DashboardOverviewRDto, DashboardRDto } from './dashboard-models';
import { DashboardPeriod } from './dashboard-period';
import { DashboardPeriodRDto } from './dashboard-period-models';

/**
 * Accès au tableau de bord (permission `reports.read`, administrateur). `get()` lit les 4 indicateurs du jour (DSH-01),
 * `overview()` l'état de la journée et le chiffre d'affaires du mois, `period()` l'analyse d'une période (DSH-05).
 */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  get(): Observable<DashboardRDto> {
    return this.http.get<DashboardRDto>('/api/v1/dashboard');
  }

  /** Ouverture et clôture du jour, CA et objectif du mois, meilleurs articles et vendeuses du mois. */
  overview(): Observable<DashboardOverviewRDto> {
    return this.http.get<DashboardOverviewRDto>('/api/v1/dashboard/overview');
  }

  /** Chiffres, courbe, répartition et classements des jours choisis, bornes comprises. */
  period(period: DashboardPeriod): Observable<DashboardPeriodRDto> {
    return this.http.get<DashboardPeriodRDto>('/api/v1/dashboard/period', {
      params: { from: period.from, to: period.to },
    });
  }
}
