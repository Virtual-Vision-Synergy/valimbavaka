import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpParams } from '@angular/common/http';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ExportService } from '../../../../shared/data-access/export-service';
import { businessToday } from '../../../../shared/models/iso-day';
import { ClosingDayTools } from './closing-day-tools';
import { formatDay } from '../../../../shared/utils/format-date';

const PAST = '2026-11-10';

/** Jour et export de la clôture (JR-06) : seule une journée verrouillée s'exporte, avec sa date. */
describe('ClosingDayTools', () => {
  let fixture: ComponentFixture<ClosingDayTools>;
  const download = vi.fn<(url: string, format: string, params: HttpParams) => unknown>();
  const chosen: (string | null)[] = [];

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const buttons = (): HTMLButtonElement[] => Array.from(host().querySelectorAll('button'));

  const choose = (date: string): void => {
    const field = host().querySelector<HTMLInputElement>('#closing-day');
    if (field) {
      field.value = formatDay(date);
      field.dispatchEvent(new Event('input'));
      field.dispatchEvent(new Event('blur'));
    }
  };

  beforeEach(async () => {
    chosen.length = 0;
    download.mockReset().mockReturnValue(of('cloture.pdf'));
    await TestBed.configureTestingModule({
      imports: [ClosingDayTools],
      providers: [provideTestTranslations(), { provide: ExportService, useValue: { download } }],
    }).compileComponents();
    fixture = TestBed.createComponent(ClosingDayTools);
    fixture.componentRef.setInput('day', null);
    fixture.componentInstance.dayChange.subscribe((day) => chosen.push(day));
    await fixture.whenStable();
  });

  it("n'exporte pas une journée encore ouverte", () => {
    expect(buttons()).toHaveLength(0);
  });

  it('exporte la journée passée affichée, en PDF puis en Excel', async () => {
    fixture.componentRef.setInput('day', PAST);
    fixture.componentRef.setInput('locked', true);
    await fixture.whenStable();

    buttons().forEach((button) => button.click());

    const calls = download.mock.calls.map(([url, format, params]) => [
      url,
      format,
      params.toString(),
    ]);
    expect(calls).toEqual([
      ['/api/v1/days/closing', 'pdf', `date=${PAST}`],
      ['/api/v1/days/closing', 'xlsx', `date=${PAST}`],
    ]);
  });

  it("choisit un jour passé, et revient à aujourd'hui avec la date du jour ou un champ vidé", () => {
    choose(PAST);
    choose(businessToday());
    choose('');

    expect(chosen).toEqual([PAST, null, null]);
  });
});
