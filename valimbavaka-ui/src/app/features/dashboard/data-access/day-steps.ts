import { StepItem } from '../../../shared/components/stepper/stepper';
import { DashboardRDto, DayProgressRDto } from './dashboard-models';

/** Heure de Madagascar (« 13:05 ») d'un instant ISO : le serveur travaille dans ce fuseau. */
export function clockTime(instant: string): string {
  return new Intl.DateTimeFormat('fr-FR', {
    hour: '2-digit',
    minute: '2-digit',
    timeZone: 'Indian/Antananarivo',
  }).format(new Date(instant));
}

type StepCode = 'OPENING' | 'SALES' | 'DELIVERIES' | 'CLOSING';

function step(
  code: StepCode,
  state: StepItem['state'],
  caption: string,
  params: StepItem['params'] = {},
): StepItem {
  return {
    labelKey: `dashboard.step.${code}.label`,
    captionKey: `dashboard.step.${code}.${caption}`,
    params,
    state,
  };
}

function deliveriesStep(day: DayProgressRDto, live: DashboardRDto): StepItem {
  const { delivered, failed, total } = live.deliveries;
  if (total === 0) {
    return step('DELIVERIES', day.status === 'CLOSED' ? 'done' : 'upcoming', 'none');
  }
  const finished = day.status === 'CLOSED' || delivered + failed === total;
  const pending = day.status === 'OPEN' ? 'current' : 'upcoming';
  return step('DELIVERIES', finished ? 'done' : pending, 'progress', { done: delivered, total });
}

/**
 * Déroulement de la journée déduit de son état réel : heures d'ouverture et de clôture enregistrées, ventes et
 * livraisons du jour. Aucune heure n'est annoncée d'avance.
 */
export function daySteps(day: DayProgressRDto, live: DashboardRDto): StepItem[] {
  const closed = day.status === 'CLOSED';
  const selling = day.status === 'OPEN' ? 'current' : 'upcoming';
  return [
    day.openedAt
      ? step('OPENING', 'done', 'done', { time: clockTime(day.openedAt) })
      : step('OPENING', 'current', 'waiting'),
    step('SALES', closed ? 'done' : selling, 'count', { tickets: live.sales.count }),
    deliveriesStep(day, live),
    day.closedAt
      ? step('CLOSING', 'done', 'done', { time: clockTime(day.closedAt) })
      : step('CLOSING', 'upcoming', 'waiting'),
  ];
}
