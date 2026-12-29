import { HttpHeaders, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { PageResponse } from '../../../../shared/models/page-response';
import {
  CommissionFollowUpRDto,
  CommissionRDto,
  SellerCommissionRDto,
} from '../../data-access/commission-models';
import { CommissionsPage } from './commissions-page';

const FOLLOW_UP_URL = '/api/v1/commissions/follow-up';
const LINES_URL = `${FOLLOW_UP_URL}/lines`;
const STATEMENT_URL = `${FOLLOW_UP_URL}/statement`;
const SELLERS_URL = '/api/v1/commissions/sellers';

const followUp = (overrides: Partial<CommissionFollowUpRDto> = {}): CommissionFollowUpRDto => ({
  sellerId: 'u1',
  sellerName: 'Miora Rakoto',
  month: '2026-11',
  from: '2026-11-01',
  to: '2026-11-30',
  commissionCount: 2,
  revenue: 17000,
  commissionAmount: 850,
  toValidateAmount: 425,
  validatedAmount: 425,
  monthlyTarget: 20000,
  targetProgressPercent: 85,
  ...overrides,
});

const commission = (overrides: Partial<CommissionRDto> = {}): CommissionRDto => ({
  id: 'c1',
  sourceType: 'SALE',
  sourceId: 's1',
  sourceNumber: 'VTE-0042',
  sellerId: 'u1',
  sellerName: 'Miora Rakoto',
  salesChannelId: 'ch1',
  salonServiceId: null,
  businessDate: '2026-11-08',
  revenue: 8500,
  baseAmount: 8500,
  base: 'REVENUE',
  rate: 5,
  rateSource: 'SELLER',
  ruleId: null,
  amount: 425,
  status: 'CALCULATED',
  costMissing: false,
  createdAt: '2026-11-08T08:30:00Z',
  ...overrides,
});

const pageOf = <T>(items: T[]): PageResponse<T> => ({
  items,
  page: 1,
  pageSize: 20,
  totalCount: items.length,
  totalPages: 1,
});

const isFollowUp = (req: { url: string }): boolean => req.url === FOLLOW_UP_URL;
const isLines = (req: { url: string }): boolean => req.url === LINES_URL;
const isSellers = (req: { url: string }): boolean => req.url === SELLERS_URL;

const sellerSummary = (sellerId: string, sellerName: string): SellerCommissionRDto => ({
  sellerId,
  sellerName,
  status: 'TO_VALIDATE',
  revenue: 17000,
  toValidateCount: 1,
  toValidateAmount: 425,
  validatedCount: 0,
  validatedAmount: 0,
});

describe('CommissionsPage', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<CommissionsPage>;
  let element: HTMLElement;

  const open = async (
    role: 'SELLER' | 'ADMIN',
    sellerId?: string,
    sellers = [sellerSummary('u1', 'Miora Rakoto'), sellerSummary('u2', 'Hanta Rabe')],
  ): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [CommissionsPage],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CommissionsPage);
    element = fixture.nativeElement as HTMLElement;
    if (sellerId) {
      fixture.componentRef.setInput('sellerId', sellerId);
    }
    fixture.detectChanges();
    if (role === 'ADMIN') {
      httpMock.expectOne(isSellers).flush(pageOf(sellers));
      if (!sellers.length) {
        await fixture.whenStable();
      }
      // Le suivi demandé n'a pas encore sa réponse : on attend l'affichage, pas la fin des requêtes.
      await vi.waitFor(() => {
        fixture.detectChanges();
        expect(element.querySelectorAll('#commission-seller option')).toHaveLength(
          sellers.length + 1,
        );
      });
      fixture.detectChanges();
    }
  };

  const answer = async (
    summary: CommissionFollowUpRDto,
    items: CommissionRDto[] = [commission()],
  ): Promise<void> => {
    httpMock.expectOne(isFollowUp).flush(summary);
    httpMock.expectOne(isLines).flush(pageOf(items));
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const text = (): string => (element.textContent ?? '').replace(/\s/g, '');

  afterEach(() => httpMock.verify());

  it('should ask the server for the month of a seller without naming any seller', async () => {
    await open('SELLER', 'u-other');

    const request = httpMock.expectOne(isFollowUp);
    expect(request.request.params.has('sellerId')).toBe(false);
    expect(request.request.params.get('month')).toMatch(/^\d{4}-\d{2}$/);
    request.flush(followUp());
    const lines = httpMock.expectOne(isLines);
    expect(lines.request.params.has('sellerId')).toBe(false);
    lines.flush(pageOf([]));
  });

  it('should show the commission of the month and the progress towards the target', async () => {
    await open('SELLER');

    await answer(followUp());

    expect(text()).toContain('850');
    expect(element.querySelector('.ring')?.getAttribute('aria-label')).toContain('85');
    expect(text()).toContain('20000');
  });

  it('should show the total of the sales next to the commission', async () => {
    await open('SELLER');

    await answer(followUp());

    const total = element.querySelector('.split div');
    expect(total?.querySelector('dt')?.textContent).toBe('Total des ventes');
    expect(total?.querySelector('dd')?.textContent).toMatch(/^\s*17\s000\s*$/);
  });

  it('should show the base, the rate, the commission and the status of each sale', async () => {
    await open('SELLER');
    const hidden = { base: 'MARGIN', baseAmount: null, rate: null } as const;

    await answer(followUp(), [
      commission(),
      commission({ id: 'c2', sourceNumber: 'VTE-0043', status: 'VALIDATED', rate: 4.5 }),
      commission({ id: 'c3', sourceNumber: 'VTE-0044', status: 'CANCELLED', ...hidden }),
    ]);

    const rows = element.querySelectorAll('tbody tr');
    expect(rows).toHaveLength(3);
    expect(rows[0].textContent).toContain('VTE-0042');
    expect(rows[0].textContent).toContain('5 %');
    expect(rows[0].textContent).toContain('Calculée');
    expect(rows[1].textContent).toMatch(/4,5 %[^]*Validée/);
    expect(rows[2].textContent).toMatch(/Marge brute\s+—[^]*Annulée/);
  });

  it('should say that no target is set instead of showing a progress ring', async () => {
    await open('SELLER');

    await answer(followUp({ monthlyTarget: null, targetProgressPercent: null }));

    expect(element.querySelector('.ring')).toBeNull();
    expect(element.textContent).toContain('Aucun objectif');
  });

  it('should let the ring stop at 100 % while the text keeps the real progress', async () => {
    await open('SELLER');

    await answer(followUp({ targetProgressPercent: 170, monthlyTarget: 5000 }));

    expect(element.querySelector('.ring-text')?.textContent).toContain('170 %');
    expect(element.querySelector('.arc')?.getAttribute('stroke-dasharray')).toMatch(
      /^(\d+\.\d+) \1$/,
    );
  });

  it('should show an empty state when there is no commission this month', async () => {
    await open('SELLER');

    await answer(followUp({ commissionCount: 0, revenue: 0, commissionAmount: 0 }), []);

    expect(element.textContent).toContain('Aucune commission ce mois-ci');
  });

  it('should ask again when another month is chosen', async () => {
    await open('SELLER');
    await answer(followUp());
    const select = element.querySelector('select') as HTMLSelectElement;
    select.value = select.options[1].value;

    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const request = httpMock.expectOne(isFollowUp);
    expect(request.request.params.get('month')).toBe(select.options[1].value);
    request.flush(followUp());
    httpMock.expectOne(isLines).flush(pageOf([]));
  });

  it('should open on the first seller of the month and let an administrator pick another', async () => {
    await open('ADMIN');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    const request = httpMock.expectOne(isFollowUp);
    expect(request.request.params.get('sellerId')).toBe('u1');
    request.flush(followUp());
    httpMock.expectOne(isLines).flush(pageOf([]));
    fixture.detectChanges();
    expect(element.querySelector('h1')?.textContent).toContain("Suivi d'une vendeuse");
    const select = element.querySelector('#commission-seller') as HTMLSelectElement;
    expect([...select.options].map((option) => option.textContent?.trim())).toEqual([
      'Choisir une vendeuse',
      'Miora Rakoto',
      'Hanta Rabe',
    ]);
    expect(select.value).toBe('u1');

    select.value = 'u2';
    select.dispatchEvent(new Event('change'));

    expect(navigate).toHaveBeenCalledWith(['/commissions'], {
      queryParams: { sellerId: 'u2', month: expect.stringMatching(/^\d{4}-\d{2}$/) },
    });
  });

  it('should tell an administrator when no seller has a commission this month', async () => {
    await open('ADMIN', undefined, []);

    httpMock.expectNone(isFollowUp);
    httpMock.expectNone(isLines);
    expect(element.textContent).toContain('Aucune vendeuse commissionnée ce mois-ci');
  });

  it('should offer no seller choice to a seller', async () => {
    await open('SELLER');
    await answer(followUp());

    expect(element.querySelector('#commission-seller')).toBeNull();
    expect(element.querySelector('h1')?.textContent).toContain('Mes commissions');
  });

  it('should send the seller named by the administrator', async () => {
    await open('ADMIN', 'u1');

    const request = httpMock.expectOne(isFollowUp);
    expect(request.request.params.get('sellerId')).toBe('u1');
    request.flush(followUp());
    const lines = httpMock.expectOne(isLines);
    expect(lines.request.params.get('sellerId')).toBe('u1');
    lines.flush(pageOf([]));
  });

  describe('export du relevé (COM-05)', () => {
    let anchorClick: ReturnType<typeof vi.spyOn>;
    const exportButtons = (): NodeListOf<HTMLButtonElement> =>
      element.querySelectorAll<HTMLButtonElement>('.export-actions button');
    const isExport = (req: { url: string }): boolean => req.url === `${STATEMENT_URL}/export`;

    beforeEach(() => {
      URL.createObjectURL = vi.fn(() => 'blob:export');
      URL.revokeObjectURL = vi.fn();
      anchorClick = vi
        .spyOn(HTMLAnchorElement.prototype, 'click')
        .mockImplementation(() => undefined);
    });

    afterEach(() => anchorClick.mockRestore());

    it('should download the xlsx of the month without naming any seller, then confirm it', async () => {
      await open('SELLER', 'u-other');
      await answer(followUp());

      exportButtons()[0].click();

      const request = httpMock.expectOne(isExport);
      expect(request.request.params.get('month')).toMatch(/^\d{4}-\d{2}$/);
      expect(request.request.params.has('sellerId')).toBe(false);
      request.flush(new Blob(['xlsx']), {
        headers: new HttpHeaders({
          'Content-Disposition': 'attachment; filename="releve-commissions.xlsx"',
        }),
      });
      expect(anchorClick).toHaveBeenCalledTimes(1);
      expect(TestBed.inject(ToastService).toasts()).toEqual([
        expect.objectContaining({
          messageKey: 'export.done',
          params: { filename: 'releve-commissions.xlsx' },
        }),
      ]);
    });

    it('should export the seller and the month chosen by the administrator, as PDF too', async () => {
      await open('ADMIN', 'u1');
      await answer(followUp());

      exportButtons()[1].click();

      const request = httpMock.expectOne((req) => req.url === `${STATEMENT_URL}/export/pdf`);
      expect(request.request.params.get('sellerId')).toBe('u1');
      request.flush(new Blob(['%PDF']));
      expect(anchorClick).toHaveBeenCalledTimes(1);
    });

    it('should tell the user when the export is refused and let her try again', async () => {
      await open('SELLER');
      await answer(followUp());

      exportButtons()[0].click();
      httpMock
        .expectOne(isExport)
        .flush(new Blob(['{}']), { status: 403, statusText: 'Forbidden' });
      await fixture.whenStable();

      expect(anchorClick).not.toHaveBeenCalled();
      expect(TestBed.inject(ToastService).toasts()).toEqual([
        expect.objectContaining({ messageKey: 'export.forbidden', tone: 'danger' }),
      ]);
      expect(exportButtons()[0].disabled).toBe(false);
    });
  });
});
