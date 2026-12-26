import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { ClosingCashRDto, ClosingChecklistRDto } from '../../data-access/closing-cash-models';
import { cashOf, closingOf } from '../../data-access/closing-testing';
import { DayClosingRDto } from '../../data-access/day-models';
import { DayClosePage } from './day-close-page';

export const CLOSING_URL = '/api/v1/days/closing';
export const CASH_URL = `${CLOSING_URL}/cash`;
export const CHECKLIST_URL = `${CLOSING_URL}/checklist`;
/** L'écriture porte toujours sa journée : un écran resté ouvert après minuit ne vise pas le lendemain. */
export const SAVE_COUNTS_URL = `${CLOSING_URL}/counts?date=2026-11-11`;
export const SAVE_CASH_URL = `${CASH_URL}?date=2026-11-11`;
export const LOCK_URL = `${CLOSING_URL}/lock?date=2026-11-11`;

const CHECKLIST: ClosingChecklistRDto = {
  deliveriesDone: 12,
  deliveriesTotal: 14,
  lateShootings: 2,
  forgottenDate: null,
  blockingDate: null,
};

/** Écran de clôture ouvert dans un test : lectures du serveur, saisies et textes affichés. */
export class ClosingPageDriver {
  readonly submit = vi.fn();
  httpMock!: HttpTestingController;
  private fixture!: ComponentFixture<DayClosePage>;

  async open(role: 'ADMIN' | 'SELLER' = 'ADMIN'): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [DayClosePage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
        { provide: OutboxService, useValue: { submit: this.submit } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    this.httpMock = TestBed.inject(HttpTestingController);
    this.fixture = TestBed.createComponent(DayClosePage);
    this.fixture.detectChanges();
  }

  async answer(
    closing: DayClosingRDto = closingOf(),
    cash: ClosingCashRDto = cashOf(),
    checklist: Partial<ClosingChecklistRDto> = {},
  ): Promise<void> {
    this.httpMock.expectOne(CLOSING_URL).flush(closing);
    this.httpMock.expectOne(CASH_URL).flush(cash);
    this.httpMock.expectOne(CHECKLIST_URL).flush({ ...CHECKLIST, ...checklist });
    await this.settle();
  }

  /** Répond à une relecture lancée par l'écran. */
  async reread(url: string, body: object): Promise<void> {
    TestBed.tick();
    this.httpMock.expectOne(url).flush(body);
    await this.settle();
  }

  /** Réponse du serveur aux deux enregistrements : stock, puis caisse. */
  answerSaves(stock: Observable<object>, cash: Observable<object>): void {
    this.submit.mockImplementation((_method: string, url: string) =>
      url === SAVE_CASH_URL ? cash : stock,
    );
  }

  async settle(): Promise<void> {
    await this.fixture.whenStable();
    this.fixture.detectChanges();
  }

  get host(): HTMLElement {
    return this.fixture.nativeElement as HTMLElement;
  }

  find<T extends HTMLElement>(selector: string): T {
    const element = this.host.querySelector<T>(selector);
    if (!element) {
      throw new Error(`Élément absent : ${selector}`);
    }
    return element;
  }

  text(selector: string): string {
    return (this.host.querySelector(selector)?.textContent ?? '').replace(/\s+/g, ' ').trim();
  }

  type(selector: string, value: string): void {
    this.change(selector, value, 'input');
  }

  choose(selector: string, value: string): void {
    this.change(selector, value, 'change');
  }

  get saveButton(): HTMLButtonElement {
    return this.find<HTMLButtonElement>('.count button');
  }

  async save(): Promise<void> {
    this.saveButton.click();
    await this.settle();
  }

  private change(selector: string, value: string, event: string): void {
    const field = this.find<HTMLInputElement | HTMLSelectElement>(selector);
    field.value = value;
    field.dispatchEvent(new Event(event));
    this.fixture.detectChanges();
  }
}

export const saved = (body: object): Observable<object> => of({ queued: false, body });

export const countField = (article: string): string => `[id="count-SHOP:${article}"]`;
export const reasonField = (article: string): string => `[id="reason-SHOP:${article}"]`;
export const noteField = (article: string): string => `${reasonField(article)} + input`;
