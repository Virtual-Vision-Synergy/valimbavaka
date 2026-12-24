import axe from 'axe-core';
import { of, throwError } from 'rxjs';
import { ApiError } from '../../../../core/http/problem-detail';
import { OIL, SAVED_LINES, SOAP, closingOf } from '../../data-access/closing-testing';
import {
  CASH_URL,
  CHECKLIST_URL,
  CLOSING_URL,
  ClosingPageDriver,
  SAVE_COUNTS_URL,
  countField,
  noteField,
  reasonField,
  saved,
} from './day-close-testing';

const GAP = 'tbody tr:first-child .gap';
const EXPLANATION = 'tbody tr:first-child .explanation';

/** Comptage du soir (JR-05, JR-11) : tout est montré à tous, seuls les motifs d'une vendeuse sont limités. */
describe('DayClosePage', () => {
  let page: ClosingPageDriver;

  beforeEach(() => (page = new ClosingPageDriver()));

  afterEach(() => page.httpMock.verify());

  it.each(['ADMIN', 'SELLER'] as const)(
    'should show the movements and propose what is expected to the %s',
    async (role) => {
      await page.open(role);
      await page.answer();

      const cells = Array.from(page.host.querySelectorAll('tbody tr:first-child td.cell-num'));
      expect(cells.slice(0, 9).map((cell) => cell.textContent?.trim())).toEqual([
        '4',
        '0',
        '30',
        '1',
        '19',
        '0',
        '0',
        '2',
        '14',
      ]);
      expect(page.find<HTMLInputElement>(countField('soap')).value).toBe('14');
      expect(page.text('.progress')).toBe('0 comptés sur 2');
      expect(page.text(EXPLANATION)).toBe('À compter');
      expect(page.saveButton.disabled).toBe(false);
    },
  );

  it('should save what is expected when nothing differs', async () => {
    await page.open('SELLER');
    await page.answer(closingOf([SOAP]));
    page.submit.mockReturnValue(saved(closingOf([{ ...SOAP, status: 'MATCHED', counted: 14 }])));

    await page.save();

    expect(page.submit).toHaveBeenCalledWith('PUT', SAVE_COUNTS_URL, {
      counts: [
        { locationId: 'store-id', articleId: 'soap', counted: 14, reason: null, note: null },
      ],
    });
    expect(page.text('.progress')).toBe('1 comptés sur 1');
    expect(page.text(EXPLANATION)).toBe('Juste');
  });

  it('should offer a seller a breakage or a loss for a missing article, without a note', async () => {
    await page.open('SELLER');
    await page.answer(closingOf([SOAP]));

    page.type(countField('soap'), '12');

    expect(page.text(GAP)).toBe('−2');
    const options = page.find(reasonField('soap')).querySelectorAll('option');
    expect(Array.from(options).map((option) => option.textContent?.trim())).toEqual([
      'Choisir un motif…',
      'Casse',
      'Vol ou perte',
    ]);
    page.choose(reasonField('soap'), 'LOSS');
    expect(page.host.querySelector(noteField('soap'))).toBeNull();

    page.submit.mockReturnValue(of({ queued: true }));
    await page.save();
    expect(page.submit.mock.calls[0][2]).toEqual({
      counts: [
        { locationId: 'store-id', articleId: 'soap', counted: 12, reason: 'LOSS', note: null },
      ],
    });
  });

  it('should ask a seller why there is one article too many', async () => {
    await page.open('SELLER');
    await page.answer(closingOf([{ ...SOAP, status: 'UNEXPLAINED', counted: 15 }]));

    page.choose(reasonField('soap'), 'OTHER');
    expect(page.saveButton.disabled).toBe(true);

    page.type(noteField('soap'), 'Retrouvé en réserve');
    expect(page.saveButton.disabled).toBe(false);
  });

  it('should compute the gap as the administrator types', async () => {
    await page.open();
    await page.answer();

    page.type(countField('soap'), '13');

    expect(page.text(GAP)).toBe('−1');
    expect(page.text('tbody a.link-arrow')).toContain('Vente oubliée');
  });

  it('should show only the lines to count, then only the gaps', async () => {
    await page.open();
    await page.answer(closingOf([SAVED_LINES[0], OIL]));
    const names = (): string[] =>
      Array.from(page.host.querySelectorAll('tbody .name')).map((name) => name.textContent ?? '');
    const chips = page.host.querySelectorAll<HTMLButtonElement>('.views button');

    chips[1].click();
    await page.settle();
    expect(names()).toEqual(['Huile de coco']);

    chips[2].click();
    await page.settle();
    expect(names()).toEqual(['Savon noir']);
  });

  it('should show the refusal of the server and keep what was typed (422)', async () => {
    await page.open();
    await page.answer();
    const refusal = new ApiError(422, 'VALIDATION_FAILED', 'Seul l’administrateur peut le dire.');
    page.submit.mockReturnValue(throwError(() => refusal));

    page.type(countField('soap'), '14');
    await page.save();

    expect(page.text('.count [role="alert"]')).toContain('Seul l’administrateur');
    expect(page.find<HTMLInputElement>(countField('soap')).value).toBe('14');
  });

  it('should show the saved count, reason and note returned by the server', async () => {
    await page.open();
    await page.answer(closingOf(SAVED_LINES));

    expect(page.find<HTMLInputElement>(countField('soap')).value).toBe('12');
    expect(page.find<HTMLSelectElement>(reasonField('soap')).value).toBe('BREAKAGE');
    expect(page.find<HTMLInputElement>(noteField('soap')).value).toBe('Deux flacons tombés');
    expect(page.saveButton.disabled).toBe(true);
  });

  it('should tell the administrator that the day is not opened (409)', async () => {
    await page.open();
    const conflict = { status: 409, statusText: 'Conflict' };

    page.httpMock
      .expectOne(CLOSING_URL)
      .flush({ code: 'CONFLICT', detail: "La journée du 11/11/2026 n'est pas ouverte." }, conflict);
    page.httpMock.expectOne(CASH_URL).flush({}, conflict);
    page.httpMock
      .expectOne(CHECKLIST_URL)
      .flush({ deliveriesDone: 0, deliveriesTotal: 0, lateShootings: 0 });
    await page.settle();

    expect(page.text('[role="alert"]')).toContain("n'est pas ouverte");
    expect(page.host.querySelector('table')).toBeNull();
  });

  it('should have no detectable accessibility violation', async () => {
    await page.open();
    await page.answer(closingOf([SAVED_LINES[0], OIL]));
    document.body.appendChild(page.host);

    const results = await axe.run(page.host, {
      runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
      rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
    });

    expect(
      results.violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`),
    ).toEqual([]);
    page.host.remove();
  });
});
