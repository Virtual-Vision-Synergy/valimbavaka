import { DashboardRDto, DayProgressRDto } from './dashboard-models';
import { DASHBOARD_TEST_VIEW, OVERVIEW_TEST_VIEW } from './dashboard-testing';
import { daySteps } from './day-steps';

const NOT_OPENED: DayProgressRDto = {
  status: null,
  openedAt: null,
  openedByName: null,
  closedAt: null,
};

const withDeliveries = (total: number, delivered: number, failed: number): DashboardRDto => ({
  ...DASHBOARD_TEST_VIEW,
  deliveries: { total, delivered, failed, onRound: 0, toPrepare: 0, cancelled: 0 },
});

const summary = (day: DayProgressRDto, live: DashboardRDto): string[] =>
  daySteps(day, live).map(
    (step) => `${step.captionKey.slice('dashboard.step.'.length)} ${step.state}`,
  );

/** Déroulement de la journée : jamais d'heure prévue, seulement l'état réel. */
describe('daySteps', () => {
  it('attend l’ouverture quand la journée n’est pas ouverte', () => {
    expect(summary(NOT_OPENED, withDeliveries(0, 0, 0))).toEqual([
      'OPENING.waiting current',
      'SALES.count upcoming',
      'DELIVERIES.none upcoming',
      'CLOSING.waiting upcoming',
    ]);
  });

  it('suit les ventes et les livraisons en cours, avec l’heure d’ouverture de Madagascar', () => {
    const steps = daySteps(OVERVIEW_TEST_VIEW.day, DASHBOARD_TEST_VIEW);

    expect(steps.map((step) => step.state)).toEqual(['done', 'current', 'current', 'upcoming']);
    expect(steps[0].params).toEqual({ time: '07:42' });
    expect(steps[1].params).toEqual({ tickets: 47 });
    expect(steps[2].params).toEqual({ done: 9, total: 14 });
  });

  it('termine les livraisons quand toutes sont livrées ou en échec', () => {
    expect(summary(OVERVIEW_TEST_VIEW.day, withDeliveries(3, 2, 1))[2]).toBe(
      'DELIVERIES.progress done',
    );
  });

  it('termine toutes les étapes d’une journée verrouillée, avec l’heure de clôture', () => {
    const closed: DayProgressRDto = {
      ...OVERVIEW_TEST_VIEW.day,
      status: 'CLOSED',
      closedAt: '2026-11-11T16:12:00Z',
    };

    const steps = daySteps(closed, DASHBOARD_TEST_VIEW);

    expect(steps.every((step) => step.state === 'done')).toBe(true);
    expect(steps[3].params).toEqual({ time: '19:12' });
  });
});
