import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { DashboardPeriod, shortcutPeriod } from '../../data-access/dashboard-period';
import { DashboardPeriodRDto } from '../../data-access/dashboard-period-models';
import { PERIOD_TEST_VIEW } from '../../data-access/dashboard-testing';
import { PeriodAnalysis } from './period-analysis';

const PERIOD_URL = '/api/v1/dashboard/period';

/** Points de `count` jours à partir du 01/01/2026, 1 000 Ar par jour. */
const points = (count: number): DashboardPeriodRDto['points'] =>
  Array.from({ length: count }, (_, index) => ({
    date: new Date(Date.UTC(2026, 0, 1 + index)).toISOString().slice(0, 10),
    revenue: 1_000,
  }));

/** DSH-05 : choix des dates, puis chiffres, courbe, répartition et classements de la période. */
describe('PeriodAnalysis', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<PeriodAnalysis>;
  let element: HTMLElement;
  let chosen: DashboardPeriod[];

  const open = async (from?: string, to?: string): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [PeriodAnalysis],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideTestTranslations()],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PeriodAnalysis);
    fixture.componentRef.setInput('from', from);
    fixture.componentRef.setInput('to', to);
    chosen = [];
    fixture.componentInstance.periodChange.subscribe((period) => chosen.push(period));
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  };

  const request = (): TestRequest => httpMock.expectOne((req) => req.url === PERIOD_URL);

  const render = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const show = async (view: DashboardPeriodRDto = PERIOD_TEST_VIEW): Promise<void> => {
    await open(view.from, view.to);
    request().flush(view);
    await render();
  };

  /** Texte d'un élément, espaces insécables et retours à la ligne ramenés à une espace. */
  const text = (node: Element | null | undefined): string =>
    (node?.textContent ?? '').replace(/[\s\u202f\u00a0]+/g, ' ').trim();

  const texts = (selector: string): string[] =>
    Array.from(element.querySelectorAll(selector)).map(text);

  const type = (index: number, value: string): void => {
    const field = element.querySelectorAll<HTMLInputElement>('vvs-date-input input')[index * 2];
    field.value = value;
    field.dispatchEvent(new Event('input'));
    field.dispatchEvent(new Event('blur'));
    TestBed.tick();
  };

  const chip = (label: string): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('.chip')).find(
      (button) => text(button) === label,
    );

  afterEach(() => httpMock.verify());

  it('ouvre sur les 7 derniers jours sans dates dans l’adresse', async () => {
    await open();

    const { params } = request().request;
    const week = shortcutPeriod('last7');
    expect(params.get('from')).toBe(week.from);
    expect(params.get('to')).toBe(week.to);
    expect(chip('7 derniers jours')?.getAttribute('aria-pressed')).toBe('true');
  });

  it('compare chaque chiffre à la période d’avant et donne ses dates', async () => {
    await show();

    expect(text(element.querySelector('.note'))).toBe(
      'Comparé à la période précédente, du 29/10/2026 au 04/11/2026.',
    );
    const [revenue, expenses, net, sales] = texts('vvs-kpi-card');
    expect(revenue).toContain('1 284 000');
    expect(revenue).toContain('+12,4 %');
    expect(revenue).toContain('Avant : 1 142 500 Ar');
    expect(expenses).toContain('84 000');
    expect(net).toContain('1 200 000');
    expect(sales).toContain('47');
    expect(sales).toContain('−6 %');
    expect(sales).toContain('Panier moyen 27 319 Ar · avant 22 850 Ar');
  });

  it('n’affiche aucun pourcentage quand la période d’avant ne se compare pas', async () => {
    const revenue = { value: 10_000, previousValue: 0, changePercent: null };
    await show({ ...PERIOD_TEST_VIEW, kpis: { ...PERIOD_TEST_VIEW.kpis, revenue } });

    expect(text(element.querySelector('vvs-kpi-card'))).not.toContain('%');
  });

  it('dessine une barre par jour avec la date et le montant exacts dans l’infobulle', async () => {
    await show();

    expect(element.querySelectorAll('.column')).toHaveLength(7);
    expect(texts('.column .label')[0]).toBe('05/11');
    expect(texts('.tip')[6]).toBe('mercredi 11/11/2026 : 241 500 Ar');
    expect(texts('.tip')[3]).toContain('08/11/2026 : 0 Ar');
    expect(text(element.querySelector('vvs-revenue-chart-card'))).toContain('Total 1 284 000 Ar');
  });

  it('serre les barres d’un mois, avec quelques dates seulement', async () => {
    await show({ ...PERIOD_TEST_VIEW, points: points(31) });

    expect(element.querySelectorAll('.column')).toHaveLength(31);
    expect(element.querySelector('.column .value')).toBeNull();
    const labels = texts('.column .label').filter((label) => label !== '');
    expect(labels).toHaveLength(7);
    expect(labels.at(-1)).toBe('31/01');
  });

  it('réunit les jours par mois au-delà de 62 jours', async () => {
    await show({ ...PERIOD_TEST_VIEW, points: points(70) });

    expect(texts('.column .label')).toEqual(['01/2026', '02/2026', '03/2026']);
    expect(texts('.tip')[0]).toBe('Du 01/01/2026 au 31/01/2026 : 31 000 Ar');
    expect(texts('.tip')[2]).toBe('Du 01/03/2026 au 11/03/2026 : 11 000 Ar');
  });

  it('dessine sous la ligne de zéro un jour dont les avoirs dépassent les ventes', async () => {
    await show({
      ...PERIOD_TEST_VIEW,
      points: [
        { date: '2026-11-10', revenue: 1_000_000 },
        { date: '2026-11-11', revenue: -1_000_000 },
      ],
    });

    const bars = Array.from(element.querySelectorAll<HTMLElement>('.column .bar'));
    expect(bars.map((bar) => bar.style.height)).toEqual(['50%', '50%']);
    expect(bars.map((bar) => bar.style.bottom)).toEqual(['50%', '0%']);
    expect(bars[1].classList).toContain('negative');
  });

  it('n’affiche pas de courbe pour un seul jour et le compare à la veille', async () => {
    await show({
      ...PERIOD_TEST_VIEW,
      from: '2026-11-11',
      previousFrom: '2026-11-10',
      previousTo: '2026-11-10',
      points: [{ date: '2026-11-11', revenue: 1_284_000 }],
    });

    expect(element.querySelector('vvs-revenue-chart-card')).toBeNull();
    expect(element.querySelector('vvs-revenue-split-card')).not.toBeNull();
    expect(text(element.querySelector('.note'))).toBe('Comparé au 10/11/2026.');
  });

  it('montre la part de chaque gamme et de chaque canal', async () => {
    await show();

    expect(texts('.range .amount')).toEqual([
      '562 000 Ar · 43,8 %',
      '436 000 Ar · 33,9 %',
      '286 000 Ar · 22,3 %',
    ]);
    expect(texts('.channels dt')).toEqual(['Boutique', 'Facebook', 'Canal désactivé']);
    expect(element.querySelector<HTMLElement>('.range .bar span')?.style.width).toBe('43.8%');
  });

  it('classe les articles et les vendeuses, l’objectif seulement s’il est donné', async () => {
    await show();

    expect(element.querySelectorAll('.article')).toHaveLength(2);
    const [miora, fara] = Array.from(element.querySelectorAll('.seller'));
    expect(text(miora)).toContain('60 %');
    expect(text(miora)).toContain('21 ventes · 325 000 Ar');
    expect(text(miora)).toContain('Objectif : 390 000 / 650 000 Ar');
    expect(fara.querySelector('[role="progressbar"]')).toBeNull();
    expect(text(fara)).toContain('15 ventes');
  });

  it('montre des états vides, sans barre ni NaN, quand rien n’a été vendu', async () => {
    const zero = { value: 0, previousValue: 0, changePercent: null };
    await show({
      ...PERIOD_TEST_VIEW,
      kpis: { revenue: zero, expenses: zero, net: zero, salesCount: zero, averageBasket: zero },
      points: PERIOD_TEST_VIEW.points.map((point) => ({ ...point, revenue: 0 })),
      byRange: PERIOD_TEST_VIEW.byRange.map((r) => ({ ...r, revenue: 0, sharePercent: 0 })),
      byChannel: PERIOD_TEST_VIEW.byChannel.map((c) => ({ ...c, revenue: 0, sharePercent: 0 })),
      topArticles: [],
      sellers: [],
    });

    expect(text(element)).toContain('Aucune vente sur la période');
    expect(text(element)).toContain('Aucun article vendu sur la période');
    expect(element.querySelector('.range')).toBeNull();
    expect(text(element)).not.toContain('NaN');
  });

  it('relit et annonce la période d’un raccourci', async () => {
    await show();

    chip('Mois dernier')?.click();
    TestBed.tick();

    const month = shortcutPeriod('lastMonth');
    const { params } = request().request;
    expect(params.get('from')).toBe(month.from);
    expect(params.get('to')).toBe(month.to);
    expect(chosen).toEqual([month]);
  });

  it('relit la période quand une date saisie JJ/MM/AAAA change', async () => {
    await show();

    type(0, '01/11/2026');

    expect(request().request.params.get('from')).toBe('2026-11-01');
    expect(chosen).toEqual([{ from: '2026-11-01', to: '2026-11-11' }]);
  });

  it('n’envoie pas une période à l’envers ou trop longue et dit pourquoi', async () => {
    await show();

    type(0, '12/11/2026');
    await render();
    expect(text(element.querySelector('.note'))).toBe(
      'La date de début doit précéder la date de fin.',
    );
    expect(element.querySelector('vvs-period-kpis')).toBeNull();

    type(0, '10/11/2025');
    await render();
    expect(text(element.querySelector('.note'))).toBe('La période ne peut pas dépasser 366 jours.');
    httpMock.expectNone((req) => req.url === PERIOD_URL);
    expect(chosen).toEqual([]);
  });

  it('garde les dates quand la lecture échoue, puis relit au réessai', async () => {
    await open('2026-11-05', '2026-11-11');
    request().flush(null, { status: 503, statusText: 'Service Unavailable' });
    await render();

    expect(element.querySelector('.picker')).not.toBeNull();
    element.querySelector<HTMLButtonElement>('[role="alert"] button')?.click();
    TestBed.tick();
    request().flush(PERIOD_TEST_VIEW);
    await render();

    expect(element.querySelectorAll('vvs-kpi-card')).toHaveLength(4);
  });
});
