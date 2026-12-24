import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DashboardOverviewRDto, DashboardRDto } from './dashboard-models';
import { DashboardPeriodRDto } from './dashboard-period-models';
import { DashboardService } from './dashboard-service';
import { DASHBOARD_TEST_VIEW, OVERVIEW_TEST_VIEW, PERIOD_TEST_VIEW } from './dashboard-testing';

describe('DashboardService', () => {
  let httpMock: HttpTestingController;
  let service: DashboardService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    service = TestBed.inject(DashboardService);
  });

  afterEach(() => httpMock.verify());

  it('should read the four indicators of the day from the API', () => {
    let received: DashboardRDto | undefined;

    service.get().subscribe((view) => (received = view));
    const request = httpMock.expectOne('/api/v1/dashboard');
    request.flush(DASHBOARD_TEST_VIEW);

    expect(request.request.method).toBe('GET');
    expect(received).toEqual(DASHBOARD_TEST_VIEW);
  });

  it('should keep a day not opened yet as null status and null stock gap', () => {
    let received: DashboardRDto | undefined;
    const closed: DashboardRDto = { ...DASHBOARD_TEST_VIEW, status: null, stockGap: null };

    service.get().subscribe((view) => (received = view));
    httpMock.expectOne('/api/v1/dashboard').flush(closed);

    expect(received?.status).toBeNull();
    expect(received?.stockGap).toBeNull();
  });

  it('should read a period from its own endpoint, both dates in the query', () => {
    let received: DashboardPeriodRDto | undefined;

    service.period({ from: '2026-11-05', to: '2026-11-11' }).subscribe((view) => (received = view));
    const request = httpMock.expectOne('/api/v1/dashboard/period?from=2026-11-05&to=2026-11-11');
    request.flush(PERIOD_TEST_VIEW);

    expect(request.request.method).toBe('GET');
    expect(received).toEqual(PERIOD_TEST_VIEW);
  });

  it('should read the state of the day and the results of the month from their own endpoint', () => {
    let received: DashboardOverviewRDto | undefined;

    service.overview().subscribe((view) => (received = view));
    const request = httpMock.expectOne('/api/v1/dashboard/overview');
    request.flush(OVERVIEW_TEST_VIEW);

    expect(request.request.method).toBe('GET');
    expect(received).toEqual(OVERVIEW_TEST_VIEW);
  });
});
