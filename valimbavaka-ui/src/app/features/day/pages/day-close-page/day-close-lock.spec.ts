import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ApiError } from '../../../../core/http/problem-detail';
import { OutboxStore } from '../../../../core/offline/outbox-store';
import {
  SAVED_LINES,
  TILL_PREPARED,
  TILL_SAVED,
  cashOf,
  closingOf,
} from '../../data-access/closing-testing';
import {
  CASH_URL,
  CHECKLIST_URL,
  CLOSING_URL,
  ClosingPageDriver,
  LOCK_URL,
  countField,
  saved,
} from './day-close-testing';

const SAVED = closingOf(SAVED_LINES);
const CLOSED = closingOf(SAVED_LINES, 'CLOSED');
const CLOSED_CASH = cashOf(TILL_SAVED, { status: 'CLOSED' });

/** Verrouillage de la clôture (JR-06) : le serveur relit les comptages enregistrés, l'écran les exige. */
describe('DayClosePage lock', () => {
  let page: ClosingPageDriver;

  const open = async (closing = SAVED, cash = cashOf(TILL_PREPARED)): Promise<void> => {
    await page.open();
    await page.answer(closing, cash);
  };

  const lockButton = (): HTMLButtonElement | null =>
    page.host.querySelector<HTMLButtonElement>('.lock button.btn-primary');

  const confirmLock = async (): Promise<void> => {
    page.find('dialog .confirm-actions .btn-primary').click();
    TestBed.tick();
  };

  // jsdom n'a pas HTMLDialogElement.close : bouchon retiré après chaque test (prototype partagé).
  beforeEach(() => {
    page = new ClosingPageDriver();
    HTMLDialogElement.prototype.close = vi.fn();
  });

  afterEach(() => {
    page.httpMock.verify();
    Reflect.deleteProperty(HTMLDialogElement.prototype, 'close');
  });

  it('should keep the lock disabled until every article is counted', async () => {
    await open(closingOf());

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('.lock .hint')).toContain('comptage est enregistré');
    expect(page.text('#count-hint')).toBe('2 articles à enregistrer.');
  });

  it('should keep the lock disabled while a gap is not explained', async () => {
    await open(closingOf([{ ...SAVED_LINES[0], status: 'UNEXPLAINED', reason: null, note: null }]));

    expect(lockButton()?.disabled).toBe(true);
  });

  it('should keep the lock disabled once the stock of a counted line moved', async () => {
    await open(closingOf([{ ...SAVED_LINES[1], status: 'MOVED' }]));

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('#count-hint')).toBe('1 article à compter ou à expliquer.');
  });

  it('should enable the lock once every count is saved and lock the day shown', async () => {
    await open();
    page.submit.mockReturnValue(saved(CLOSED));

    expect(lockButton()?.disabled).toBe(false);
    await confirmLock();
    await page.reread(CASH_URL, CLOSED_CASH);

    expect(page.submit).toHaveBeenCalledWith('POST', LOCK_URL);
    expect(page.text('.locked-banner')).toContain('Journée verrouillée à');
    expect(lockButton()).toBeNull();
    expect(page.host.querySelector('tbody input')).toBeNull();
  });

  it('should keep the lock disabled until the kept float is written (JR-14)', async () => {
    await open(SAVED, cashOf(TILL_SAVED));

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('#count-hint')).toBe('Fond de caisse gardé à écrire : Boutique.');

    page.type('#cash-float', '485000');

    expect(lockButton()?.disabled).toBe(false);
  });

  it('should keep the lock disabled until the rest is prepared for the owner (JR-14)', async () => {
    await open(SAVED, cashOf({ ...TILL_SAVED, suggestedFloat: 50000 }));

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('#count-hint')).toContain('Décaissement à préparer : Boutique');
  });

  it('should wait for an older day left open, and lead to it (JR-15)', async () => {
    const older = { forgottenDate: '2026-11-10', blockingDate: '2026-11-10' };
    await page.open();
    await page.answer(SAVED, cashOf(TILL_PREPARED), older);

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('#lock-hint')).toContain("Clôturez d'abord la journée du mardi 10/11/2026");
    expect(page.text('vvs-closing-day-notice')).toContain('elle est restée ouverte');

    page.find('vvs-closing-day-notice button').click();
    TestBed.tick();

    const query = '?date=2026-11-10';
    const conflict = { status: 409, statusText: 'Conflict' };
    page.httpMock.expectOne(`${CLOSING_URL}${query}`).flush({ status: 409 }, conflict);
    page.httpMock.expectOne(`${CASH_URL}${query}`).flush({ status: 409 }, conflict);
    page.httpMock.expectOne(`${CHECKLIST_URL}${query}`).flush({ ...older, blockingDate: null });
  });

  it('should not prepare the cash of the owner while an older day is open (JR-15)', async () => {
    await page.open('SELLER');
    await page.answer(SAVED, cashOf({ ...TILL_SAVED, suggestedFloat: 50000 }), {
      blockingDate: '2026-11-10',
    });

    expect(page.find<HTMLButtonElement>('.cash-prepare').disabled).toBe(true);
    expect(page.text('#prepare-hint')).toContain('mardi 10/11/2026');
    expect(page.text('#count-hint')).toContain('mardi 10/11/2026');
  });

  it('should let the day be locked when the forgotten day blocks nothing (JR-15)', async () => {
    await page.open();
    await page.answer(SAVED, cashOf(TILL_PREPARED), { forgottenDate: '2026-11-08' });

    expect(lockButton()?.disabled).toBe(false);
    expect(page.text('vvs-closing-day-notice')).toContain("n'a pas été clôturée");
  });

  it('should announce how many gaps the lock will correct', async () => {
    await open();

    expect(page.text('dialog .correction')).toBe(
      '1 écart : le stock prendra les quantités comptées.',
    );
  });

  it('should show the refusal of the server when the lock is refused (422)', async () => {
    await open();
    const refusal = new ApiError(422, 'VALIDATION_FAILED', 'Un motif est obligatoire : ART-0031.');
    page.submit.mockReturnValue(throwError(() => refusal));

    await confirmLock();
    page.httpMock.expectOne(CLOSING_URL).flush(SAVED);
    await page.reread(CASH_URL, cashOf(TILL_PREPARED));

    expect(page.text('.lock [role="alert"]')).toContain('Un motif est obligatoire');
    expect(page.host.querySelector('.locked-banner')).toBeNull();
  });

  it('should leave the day open when the lock is only queued for the network', async () => {
    await open();
    page.submit.mockReturnValue(of({ queued: true }));

    await confirmLock();

    expect(page.host.querySelector('.locked-banner')).toBeNull();
    expect(lockButton()?.disabled).toBe(false);
  });

  it('should keep the lock disabled while the expected cash is not counted', async () => {
    await open(SAVED, cashOf());

    expect(lockButton()?.disabled).toBe(true);
    expect(page.text('#count-hint')).toContain('Boutique');
  });

  it('should allow the lock without a count when no cash is expected', async () => {
    await open(SAVED, cashOf({ expected: 0, required: false }));

    expect(lockButton()?.disabled).toBe(false);
  });

  it('should keep the lock disabled while something typed is not saved', async () => {
    await open();
    page.type('#cash-counted', '487000');
    expect(lockButton()?.disabled).toBe(true);

    page.type('#cash-counted', '486500');
    expect(lockButton()?.disabled).toBe(false);

    page.type(countField('oil'), '5');
    expect(lockButton()?.disabled).toBe(true);
  });

  it('should keep the lock disabled while this device holds an entry of any account', async () => {
    await open();
    expect(lockButton()?.disabled).toBe(false);

    await TestBed.inject(OutboxStore).put({
      id: 'e1',
      ownerId: 'autre-compte',
      method: 'POST',
      url: '/api/v1/sales',
      body: {},
      createdAt: 1,
      attempts: 0,
      status: 'PENDING',
    });
    await page.settle();

    expect(page.text('.checks a')).toContain('1 à envoyer ou à traiter');
    expect(page.find('.checks a').getAttribute('href')).toBe('/synchronisation');
    expect(lockButton()?.disabled).toBe(true);
  });

  it('should let the warnings of the checklist pass', async () => {
    await open();

    expect(page.text('.checks')).toContain('12 / 14');
    expect(lockButton()?.disabled).toBe(false);
  });

  it('should show dashes for the cash of a day closed before it was recorded', async () => {
    const unknown = {
      expected: null,
      otherMethods: null,
      cashExpenses: null,
      withdrawals: null,
      openingFloat: null,
    };
    await open(CLOSED, cashOf(unknown, { status: 'CLOSED' }));

    expect(page.host.querySelector('.cash-expected')).toBeNull();
    expect(page.text('.cash dl .cash-row')).toBe('Espèces comptées —');
    expect(page.host.querySelector('#cash-counted')).toBeNull();
  });

  it('should show a day already closed as read only, with the explanation of its gaps', async () => {
    await open(CLOSED, CLOSED_CASH);

    expect(page.text('.locked-banner')).toContain('consultation seule');
    expect(lockButton()).toBeNull();
    expect(page.host.querySelector('tbody input')).toBeNull();
    expect(page.text('tbody .explanation')).toBe('Casse Deux flacons tombés');
  });
});
