import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ClosingGapEntryRDto } from '../../data-access/closing-gap-models';
import { CASH_GAP, SOAP_GAP } from '../../data-access/closing-testing';
import { ClosingGapsPage } from './closing-gaps-page';

const URL = '/api/v1/days/closing/gaps';

/** Écarts à vérifier (JR-09) : ce que les vendeuses ont expliqué, ce que l'administrateur décide. */
describe('ClosingGapsPage', () => {
  let fixture: ComponentFixture<ClosingGapsPage>;
  let httpMock: HttpTestingController;

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const text = (selector: string): string =>
    (host().querySelector(selector)?.textContent ?? '').replace(/\s+/g, ' ').trim();
  const request = (): TestRequest => httpMock.expectOne((call) => call.url === URL);
  const answer = async (call: TestRequest, ...items: ClosingGapEntryRDto[]): Promise<void> => {
    call.flush({ items, page: 1, pageSize: 10, totalCount: items.length, totalPages: 1 });
    await fixture.whenStable();
    fixture.detectChanges();
  };

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [ClosingGapsPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTestTranslations(),
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClosingGapsPage);
    fixture.detectChanges();
  });

  afterEach(() => httpMock.verify());

  it('should ask for the gaps to review of every day', async () => {
    const call = request();
    expect(call.request.params.get('status')).toBe('TO_REVIEW');
    expect(call.request.params.has('from')).toBe(false);

    await answer(call);

    expect(host().textContent).toContain('Aucun écart à vérifier.');
  });

  it('should show the gap, its value, what the seller said and that « Autre » waits for an approval', async () => {
    await answer(request(), SOAP_GAP, CASH_GAP);

    const soap = text('tbody tr:first-child');
    expect(soap).toContain('Savon noir');
    expect(soap).toContain('11/11/2026');
    expect(soap).toContain('−2 −30 000 Ar compté 12, attendu 14');
    expect(soap).toContain('Autre « Donnés à une cliente » par Lova Andria');
    expect(soap).toContain('À approuver');
    const cash = text('tbody tr:last-child');
    expect(cash).toContain('Caisse');
    expect(cash).toContain('−1 500 Ar compté 485 000 Ar, attendu 486 500 Ar');
    expect(cash).toContain('À vérifier');
  });

  it('should show the first gap seen and the leads given by the other gaps', async () => {
    const hints = [{ type: 'FORGOTTEN_SALE' as const, article: null }];
    await answer(request(), { ...SOAP_GAP, seenGap: -3, hints });

    expect(text('tbody tr')).toContain('premier écart vu −3');
    expect(text('.hint')).toContain('vente oubliée');
  });

  it('should record the decision then read the list again', async () => {
    await answer(request(), SOAP_GAP);

    host().querySelector<HTMLButtonElement>('.action button')?.click();
    fixture.detectChanges();
    host().querySelector('dialog form')?.dispatchEvent(new Event('submit'));
    const review = httpMock.expectOne(`${URL}/gap-1/review`);
    expect(review.request.method).toBe('PUT');
    expect(review.request.body).toEqual({ reason: 'OTHER', note: null });
    review.flush({ ...SOAP_GAP, status: 'REVIEWED', finalReason: 'OTHER' });
    TestBed.tick();
    await answer(request());

    expect(host().querySelector('dialog')).toBeNull();
    expect(host().textContent).toContain('Aucun écart à vérifier.');
  });

  it('should show who decided what among the reviewed gaps', async () => {
    await answer(request());

    host().querySelectorAll<HTMLButtonElement>('vvs-filter-chips button')[1].click();
    TestBed.tick();
    const call = request();
    expect(call.request.params.get('status')).toBe('REVIEWED');
    await answer(call, {
      ...SOAP_GAP,
      status: 'REVIEWED',
      finalReason: 'LOSS',
      reviewNote: 'Vu avec Lova',
      reviewedBy: 'Miora Randria',
    });

    expect(text('tbody tr')).toContain('Vérifié Vol ou perte · par Miora Randria « Vu avec Lova »');
    expect(text('.action button')).toBe('Modifier');
  });
});
