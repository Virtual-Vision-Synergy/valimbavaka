import {
  DayStatusRDto,
  StockAlertView,
  WithdrawalView,
  backupNotifications,
  dayNotifications,
  gapNotifications,
  preparedNotifications,
  stockNotifications,
  withdrawalNotifications,
} from './notification-sources';

const alerts = (totalCount: number, ...quantities: number[]) => ({
  items: quantities.map((quantity, index): StockAlertView => ({
    articleId: `article-${index}`,
    name: `Article ${index}`,
    quantity,
  })),
  page: 1,
  pageSize: 100,
  totalCount,
  totalPages: 1,
});

const DAY: DayStatusRDto = {
  businessDate: '2026-12-21',
  previousDay: '2026-12-20',
  previousDayStatus: 'CLOSED',
  status: 'OPEN',
};
/** 18:00 à Antananarivo (UTC+3). */
const SIX_PM = new Date('2026-12-21T15:00:00Z');
const JUST_BEFORE_SIX_PM = new Date('2026-12-21T14:59:00Z');

describe('stockNotifications', () => {
  it('ne dit rien sans alerte', () => {
    expect(stockNotifications(alerts(0))).toEqual([]);
  });

  it('nomme 5 ruptures au plus et regroupe tout le reste', () => {
    const result = stockNotifications(alerts(9, 0, 0, 0, 0, 0, 0, 2, 3, 4));

    expect(result).toHaveLength(6);
    expect(result[0].params).toEqual({ article: 'Article 0' });
    expect(result[5]).toMatchObject({ id: 'stock:low:4', params: { count: 4 } });
  });

  it('ne regroupe rien quand chaque alerte est une rupture nommée', () => {
    expect(stockNotifications(alerts(2, 0, 0)).map((item) => item.id)).toEqual([
      'stock:out:article-0',
      'stock:out:article-1',
    ]);
  });
});

describe('backupNotifications (SYS-20)', () => {
  const UP_TO_DATE = {
    lastBackupAt: '2026-12-21T14:30:00Z',
    backupLate: false,
    lastCopyAt: null,
    copyLate: false,
  };

  it('ne dit rien quand tout est à jour', () => {
    expect(backupNotifications(UP_TO_DATE, SIX_PM)).toEqual([]);
  });

  it('dit la date de la dernière sauvegarde, à revoir chaque jour', () => {
    const status = { ...UP_TO_DATE, lastBackupAt: '2026-12-19T14:30:00Z', backupLate: true };

    expect(backupNotifications(status, SIX_PM)).toEqual([
      expect.objectContaining({
        id: 'backup:late:2026-12-21',
        messageKey: 'notifications.item.backupLate',
        params: { date: '19/12/2026 17:30' },
      }),
    ]);
  });

  it("signale à part la copie hors du poste, même si elle n'a jamais été faite", () => {
    const status = { ...UP_TO_DATE, copyLate: true };

    expect(backupNotifications(status, SIX_PM)[0]).toMatchObject({
      id: 'backup:copy:2026-12-21',
      params: { date: '—' },
    });
  });
});

describe('withdrawalNotifications', () => {
  it('dit combien, à qui et qui a saisi', () => {
    const item = {
      id: 'dep-1',
      businessDate: '2026-12-21',
      status: 'VALIDATED' as const,
      amount: 500000,
      receivedAmount: 500000,
      beneficiary: 'Le chef',
      recordedByName: 'Hanta R.',
      createdAt: '2026-12-21T14:30:00Z',
    };

    expect(withdrawalNotifications([], SIX_PM)).toEqual([]);
    expect(withdrawalNotifications([item], SIX_PM)[0]).toMatchObject({
      id: 'cash:withdrawal:dep-1',
      params: { beneficiary: 'Le chef', author: 'Hanta R.' },
      route: '/withdrawals',
      minutesAgo: 30,
    });
  });
});

describe('preparedNotifications', () => {
  it("rappelle l'argent préparé, par qui et de quel jour (DEP-04)", () => {
    const item: WithdrawalView = {
      id: 'dec-5',
      businessDate: '2026-12-20',
      status: 'PREPARED',
      amount: 929420,
      receivedAmount: null,
      beneficiary: 'Le chef',
      recordedByName: 'Hanta R.',
      createdAt: '2026-12-21T14:00:00Z',
    };

    expect(preparedNotifications([item], SIX_PM)[0]).toMatchObject({
      id: 'cash:prepared:dec-5',
      messageKey: 'notifications.item.withdrawalPrepared',
      params: { author: 'Hanta R.', date: '20/12/2026' },
      route: '/withdrawals',
      minutesAgo: 60,
    });
  });
});

describe('gapNotifications', () => {
  it('ne dit rien quand aucun écart n’attend', () => {
    expect(gapNotifications(alerts(0))).toEqual([]);
  });

  it('compte les écarts à vérifier et redevient non lue quand leur nombre change', () => {
    expect(gapNotifications(alerts(3))).toEqual([
      expect.objectContaining({ id: 'gap:review:3', params: { count: 3 }, route: '/day/gaps' }),
    ]);
    expect(gapNotifications(alerts(4))[0].id).toBe('gap:review:4');
  });
});

describe('dayNotifications', () => {
  it('signale la journée précédente restée ouverte', () => {
    const result = dayNotifications({ ...DAY, previousDayStatus: 'OPEN' }, JUST_BEFORE_SIX_PM);

    expect(result).toHaveLength(1);
    expect(result[0]).toMatchObject({
      messageKey: 'notifications.item.previousDayOpen',
      params: { date: '20/12/2026' },
    });
  });

  it('signale la journée du jour encore ouverte à partir de 18 h, heure de la boutique', () => {
    expect(dayNotifications(DAY, JUST_BEFORE_SIX_PM)).toEqual([]);
    expect(dayNotifications(DAY, SIX_PM).map((item) => item.id)).toEqual([
      'day:closing:2026-12-21',
    ]);
  });

  it("ne dit rien d'une journée clôturée, pas encore ouverte, ou sans journée précédente", () => {
    expect(dayNotifications({ ...DAY, status: 'CLOSED' }, SIX_PM)).toEqual([]);
    expect(
      dayNotifications(
        { ...DAY, status: null, previousDay: null, previousDayStatus: null },
        SIX_PM,
      ),
    ).toEqual([]);
  });
});
