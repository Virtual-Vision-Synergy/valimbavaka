import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { DayClosePage } from './day-close-page';

const URL = '/api/v1/days/closing';
const FORGOTTEN = '2026-11-10';

/** Journée oubliée (JR-06) : signalée même quand celle d'aujourd'hui n'est pas ouverte, puis clôturée avec sa date. */
describe('DayClosePage forgotten day', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<DayClosePage>;
  const submit = vi.fn();

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;

  const noticeButton = (): HTMLButtonElement | null =>
    host().querySelector<HTMLButtonElement>('vvs-closing-day-notice button');

  /** Répond aux trois lectures d'aujourd'hui, pas encore ouvert. */
  const answerToday = async (forgottenDate: string | null): Promise<void> => {
    const conflict = { status: 409, statusText: 'Conflict' };
    httpMock.expectOne(URL).flush({ code: 'CONFLICT' }, conflict);
    httpMock.expectOne(`${URL}/cash`).flush({ code: 'CONFLICT' }, conflict);
    httpMock
      .expectOne(`${URL}/checklist`)
      .flush({ deliveriesDone: 0, deliveriesTotal: 0, lateShootings: 0, forgottenDate });
    await settle();
  };

  const showForgottenDay = async (): Promise<void> => {
    noticeButton()?.click();
    TestBed.tick();
    const day = { businessDate: FORGOTTEN, status: 'OPEN' };
    httpMock
      .expectOne(`${URL}?date=${FORGOTTEN}`)
      .flush({ ...day, businessDayId: 'day-id', locations: [] });
    httpMock.expectOne(`${URL}/cash?date=${FORGOTTEN}`).flush({
      ...day,
      locations: [],
      servicesCount: 0,
      servicesTotal: 0,
      salesTotal: 0,
      expensesTotal: 0,
      netTotal: 0,
    });
    httpMock.expectOne(`${URL}/checklist?date=${FORGOTTEN}`).flush({
      deliveriesDone: 0,
      deliveriesTotal: 0,
      lateShootings: 0,
      forgottenDate: FORGOTTEN,
    });
    await settle();
  };

  beforeEach(async () => {
    submit.mockReset().mockReturnValue(of({ queued: true }));
    HTMLDialogElement.prototype.close = vi.fn();
    await TestBed.configureTestingModule({
      imports: [DayClosePage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
        { provide: OutboxService, useValue: { submit } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DayClosePage);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
  });

  it('should show no notice when every past day is closed', async () => {
    await answerToday(null);

    expect(noticeButton()).toBeNull();
  });

  it('should name the forgotten day even when today is not opened', async () => {
    await answerToday(FORGOTTEN);

    expect(host().querySelector('vvs-closing-day-notice')?.textContent).toContain(
      'mardi 10/11/2026',
    );
  });

  it('should read then lock the forgotten day with its date', async () => {
    await answerToday(FORGOTTEN);
    await showForgottenDay();

    host().querySelector<HTMLButtonElement>('dialog .confirm-actions .btn-primary')?.click();

    expect(submit).toHaveBeenCalledWith('POST', `${URL}/lock?date=${FORGOTTEN}`);
  });

  it('should come back to today', async () => {
    await answerToday(FORGOTTEN);
    await showForgottenDay();

    noticeButton()?.click();
    TestBed.tick();

    await answerToday(null);
    expect(noticeButton()).toBeNull();
  });

  it('should show a past day chosen by its date, then say when it was never opened', async () => {
    await answerToday(null);
    const field = host().querySelector<HTMLInputElement>('#closing-day');
    if (field) {
      field.value = '08/11/2026';
      field.dispatchEvent(new Event('input'));
    }
    TestBed.tick();

    const conflict = { status: 409, statusText: 'Conflict' };
    httpMock.expectOne(`${URL}?date=2026-11-08`).flush({ code: 'CONFLICT' }, conflict);
    httpMock.expectOne(`${URL}/cash?date=2026-11-08`).flush({ code: 'CONFLICT' }, conflict);
    httpMock
      .expectOne(`${URL}/checklist?date=2026-11-08`)
      .flush({ deliveriesDone: 0, deliveriesTotal: 0, lateShootings: 0, forgottenDate: null });
    await settle();

    expect(host().querySelector('[role="alert"]')?.textContent).toContain('dimanche 08/11/2026');
    expect(noticeButton()).not.toBeNull();
  });
});
