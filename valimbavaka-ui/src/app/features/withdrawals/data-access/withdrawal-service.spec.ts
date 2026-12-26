import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { OutboxService } from '../../../core/offline/outbox-service';
import { ExportService } from '../../../shared/data-access/export-service';
import { WithdrawalWDto } from './withdrawal-models';
import { WithdrawalService } from './withdrawal-service';

const PERIOD = { from: '2026-12-01', to: '2026-12-23' };

describe('WithdrawalService', () => {
  const submit = vi.fn();
  const download = vi.fn();
  let http: HttpTestingController;
  let sut: WithdrawalService;

  beforeEach(() => {
    submit.mockReset().mockReturnValue(of({ queued: true }));
    download.mockReset().mockReturnValue(of('decaissements.xlsx'));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: OutboxService, useValue: { submit } },
        { provide: ExportService, useValue: { download } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    sut = TestBed.inject(WithdrawalService);
  });

  afterEach(() => http.verify());

  it("n'envoie que les filtres renseignés", () => {
    sut.list({ page: 2, size: 10, ...PERIOD }).subscribe();

    const request = http.expectOne((req) => req.url === '/api/v1/withdrawals');
    expect(request.request.params.toString()).toBe('page=2&size=10&from=2026-12-01&to=2026-12-23');
  });

  it('enregistre un décaissement par la file hors ligne', () => {
    const body: WithdrawalWDto = {
      amount: 300000,
      stockLocationId: 'store',
      beneficiary: 'Le chef',
      reason: null,
    };

    sut.record(body).subscribe();

    expect(submit).toHaveBeenCalledWith('POST', '/api/v1/withdrawals', body);
  });

  it('confirme en ligne le montant reçu (DEP-04)', () => {
    const body = { received: 290000, beneficiary: 'Le chef' };

    sut.confirm('dec-1', body).subscribe();

    const request = http.expectOne('/api/v1/withdrawals/dec-1/confirmation');
    expect([request.request.method, request.request.body]).toEqual(['POST', body]);
  });

  it('exporte la période sans les décaissements annulés', () => {
    sut.export('xlsx', PERIOD).subscribe();

    const [url, format, params] = download.mock.calls[0];
    expect([url, format]).toEqual(['/api/v1/withdrawals', 'xlsx']);
    expect(params.get('status')).toBe('VALIDATED');
    expect(params.get('from')).toBe('2026-12-01');
  });
});
