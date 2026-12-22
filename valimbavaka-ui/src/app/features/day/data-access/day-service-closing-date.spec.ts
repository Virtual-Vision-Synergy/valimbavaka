import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { OutboxService } from '../../../core/offline/outbox-service';
import { DayService } from './day-service';

describe('DayService closing date', () => {
  const submit = vi.fn();

  beforeEach(() => {
    submit.mockReset().mockReturnValue(of({ queued: true }));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: OutboxService, useValue: { submit } },
      ],
    });
  });

  it('ajoute la date d’une journée oubliée à chaque appel de clôture (JR-06)', () => {
    const service = TestBed.inject(DayService);
    const http = TestBed.inject(HttpTestingController);
    const day = '2026-11-10';

    service.closing(day).subscribe();
    service.cash(day).subscribe();
    service.checklist(day).subscribe();
    service.saveCounts({ counts: [] }, day).subscribe();
    service.saveCash({ counts: [] }, day).subscribe();
    service.lock(day).subscribe();

    http.expectOne('/api/v1/days/closing?date=2026-11-10');
    http.expectOne('/api/v1/days/closing/cash?date=2026-11-10');
    http.expectOne('/api/v1/days/closing/checklist?date=2026-11-10');
    expect(submit.mock.calls.map((call) => String(call[1]))).toEqual([
      '/api/v1/days/closing/counts?date=2026-11-10',
      '/api/v1/days/closing/cash?date=2026-11-10',
      '/api/v1/days/closing/lock?date=2026-11-10',
    ]);
  });
});
