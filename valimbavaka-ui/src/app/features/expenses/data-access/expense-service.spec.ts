import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { OutboxService } from '../../../core/offline/outbox-service';
import { ExportService } from '../../../shared/data-access/export-service';
import { ExpenseWDto } from './expense-models';
import { ExpenseService } from './expense-service';

const PERIOD = { from: '2026-12-01', to: '2026-12-23' };

describe('ExpenseService', () => {
  const submit = vi.fn();
  const download = vi.fn();
  let http: HttpTestingController;
  let sut: ExpenseService;

  beforeEach(() => {
    submit.mockReset().mockReturnValue(of({ queued: true }));
    download.mockReset().mockReturnValue(of('depenses.xlsx'));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: OutboxService, useValue: { submit } },
        { provide: ExportService, useValue: { download } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    sut = TestBed.inject(ExpenseService);
  });

  afterEach(() => http.verify());

  it("n'envoie que les filtres renseignés", () => {
    sut.list({ page: 2, size: 10, ...PERIOD, category: 'MEAL' }).subscribe();

    const request = http.expectOne((req) => req.url === '/api/v1/expenses');
    expect(request.request.params.toString()).toBe(
      'page=2&size=10&from=2026-12-01&to=2026-12-23&category=MEAL',
    );
  });

  it('enregistre une dépense par la file hors ligne', () => {
    const body: ExpenseWDto = {
      amount: 15000,
      category: 'MEAL',
      paymentMethod: 'CASH',
      stockLocationId: 'store',
      reason: 'déjeuner',
      beneficiary: null,
    };

    sut.record(body).subscribe();

    expect(submit).toHaveBeenCalledWith('POST', '/api/v1/expenses', body);
  });

  it('exporte la période sans les dépenses annulées', () => {
    sut.export('xlsx', PERIOD).subscribe();

    const [url, format, params] = download.mock.calls[0];
    expect([url, format]).toEqual(['/api/v1/expenses', 'xlsx']);
    expect(params.get('status')).toBe('VALIDATED');
    expect(params.get('from')).toBe('2026-12-01');
  });
});
