import { ROLE_PERMISSIONS } from '../auth/auth-testing';
import { hasSubEntry, visibleSections } from './menu';

const labelsFor = (role: string): string[] =>
  visibleSections((permission) => ROLE_PERMISSIONS[role].includes(permission)).flatMap((section) =>
    section.items.map((item) => item.labelKey),
  );

describe('visibleSections', () => {
  it('should show every module to the administrator', () => {
    const labels = labelsFor('ADMIN');

    expect(labels).toContain('menu.item.users');
    expect(labels).toContain('menu.item.suppliers');
    expect(labels).toContain('menu.item.reports');
    expect(labels).toContain('menu.item.journal');
    expect(labels).toContain('menu.item.commissionRules');
    expect(labels).toContain('menu.item.commissionList');
    expect(labels).toContain('menu.item.salonCatalog');
    expect(labels).toContain('menu.item.dayLive');
    expect(labels).toContain('menu.item.dayClose');
    expect(labels).toContain('menu.item.dayGaps');
    expect(labels).toContain('menu.item.withdrawals');
  });

  it('should show day opening and closing, sales, deliveries, catalogue and production but no administration to a seller', () => {
    const labels = labelsFor('SELLER');

    expect(labels).toEqual(
      expect.arrayContaining([
        'menu.item.dashboard',
        'menu.item.dayOpen',
        'menu.item.dayClose',
        'menu.item.articles',
        'menu.item.stocks',
        'menu.item.production',
        'menu.item.sales',
        'menu.item.expenses',
        'menu.item.deliveries',
        'menu.item.commissions',
        'menu.item.salonCatalog',
      ]),
    );
    expect(labels).not.toContain('menu.item.users');
    expect(labels).not.toContain('menu.item.journal');
    expect(labels).not.toContain('menu.item.withdrawals');
    expect(labels).not.toContain('menu.item.dayLive');
    expect(labels).not.toContain('menu.item.dayGaps');
    expect(labels).not.toContain('menu.item.commissionRules');
    expect(labels).not.toContain('menu.item.commissionList');
  });

  it('should show only the dashboard and deliveries to a delivery driver', () => {
    expect(labelsFor('DELIVERY_DRIVER')).toEqual(['menu.item.dashboard', 'menu.item.deliveries']);
  });

  it('should drop sections that have no allowed item', () => {
    const titles = visibleSections((permission) => permission === 'deliveries.read').map(
      (section) => section.titleKey,
    );

    expect(titles).toEqual(['menu.section.commerce']);
  });

  it('should light an entry on its exact page only when another entry sits below it', () => {
    expect(hasSubEntry('/commissions')).toBe(true);
    expect(hasSubEntry('/services')).toBe(true);
    expect(hasSubEntry('/stocks')).toBe(false);
  });
});
