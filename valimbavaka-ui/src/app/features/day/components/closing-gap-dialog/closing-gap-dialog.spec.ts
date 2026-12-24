import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ClosingGapEntryRDto } from '../../data-access/closing-gap-models';
import { CASH_GAP, SOAP_GAP } from '../../data-access/closing-testing';
import { ClosingGapDialog } from './closing-gap-dialog';

/** Décision de l'administrateur (JR-09) : elle part du motif de la vendeuse, il le confirme ou le change. */
describe('ClosingGapDialog', () => {
  let fixture: ComponentFixture<ClosingGapDialog>;
  let httpMock: HttpTestingController;
  let reviewed: number;

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const reason = (): HTMLSelectElement => host().querySelector<HTMLSelectElement>('#gap-reason')!;
  const confirm = (): HTMLButtonElement =>
    host().querySelector<HTMLButtonElement>('button[type="submit"]')!;
  const submit = (): void => {
    host().querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  const open = async (gap: ClosingGapEntryRDto): Promise<void> => {
    reviewed = 0;
    await TestBed.configureTestingModule({
      imports: [ClosingGapDialog],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClosingGapDialog);
    fixture.componentRef.setInput('gap', gap);
    fixture.componentInstance.reviewed.subscribe(() => reviewed++);
    fixture.detectChanges();
  };

  afterEach(() => httpMock.verify());

  it('should start from the reason of the seller and send the one kept with a note', async () => {
    await open(SOAP_GAP);
    expect(reason().value).toBe('OTHER');
    expect(host().textContent).toContain('« Donnés à une cliente »');

    reason().value = 'LOSS';
    reason().dispatchEvent(new Event('change'));
    const note = host().querySelector<HTMLTextAreaElement>('#gap-note')!;
    note.value = '  Vu avec Lova ';
    note.dispatchEvent(new Event('input'));
    submit();

    const call = httpMock.expectOne('/api/v1/days/closing/gaps/gap-1/review');
    expect(call.request.body).toEqual({ reason: 'LOSS', note: 'Vu avec Lova' });
    call.flush({ ...SOAP_GAP, status: 'REVIEWED' });
    expect(reviewed).toBe(1);
  });

  it('should require a reason for an article', async () => {
    await open({ ...SOAP_GAP, reason: null });

    expect(confirm().disabled).toBe(true);
    submit();
    expect(reviewed).toBe(0);
  });

  it('should let the administrator settle a cash gap without a reason', async () => {
    await open(CASH_GAP);

    expect(confirm().disabled).toBe(false);
    submit();
    const call = httpMock.expectOne('/api/v1/days/closing/gaps/gap-2/review');
    expect(call.request.body).toEqual({ reason: null, note: null });
    call.flush(CASH_GAP);
  });

  it('should show the refusal of the server and stay open', async () => {
    await open(SOAP_GAP);

    submit();
    httpMock
      .expectOne('/api/v1/days/closing/gaps/gap-1/review')
      .flush(
        { status: 404, code: 'NOT_FOUND', detail: 'Écart introuvable.' },
        { status: 404, statusText: 'Not Found' },
      );
    fixture.detectChanges();

    expect(host().querySelector('[role="alert"]')?.textContent).toContain('Écart introuvable.');
    expect(reviewed).toBe(0);
  });
});
