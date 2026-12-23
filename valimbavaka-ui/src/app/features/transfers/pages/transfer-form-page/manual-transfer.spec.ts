import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import axe from 'axe-core';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { StockService } from '../../../stocks/data-access/stock-service';
import { TransferService } from '../../data-access/transfer-service';
import { TransferFormPage } from './transfer-form-page';

const LOCATIONS = [
  { id: 'warehouse-id', code: 'WAREHOUSE', label: 'Entrepôt' },
  { id: 'store-id', code: 'STORE', label: 'Boutique' },
];

const SOAP = {
  articleId: 'soap',
  code: 'ART-0001',
  name: 'Savon noir',
  locations: [{ locationId: 'warehouse-id', code: 'WAREHOUSE', label: 'Entrepôt', quantity: 40 }],
};

/** Transfert manuel : la même saisie que le retour, ouverte par la route `/transfers/new`. */
describe('TransferFormPage (transfert manuel)', () => {
  const create = vi.fn();
  const recordReturn = vi.fn();
  let harness: RouterTestingHarness;
  let element: HTMLElement;

  beforeEach(async () => {
    create.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'transfers/new', component: TransferFormPage, data: { kind: 'MANUAL' } },
        ]),
        provideTestTranslations(),
        { provide: TransferService, useValue: { create, recordReturn } },
        { provide: ReferentialService, useValue: { listStockLocations: () => of(LOCATIONS) } },
        { provide: StockService, useValue: { quantities: () => of([SOAP]) } },
      ],
    });
  });

  const open = async (role: 'ADMIN' | 'SELLER' = 'ADMIN'): Promise<void> => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    harness = await RouterTestingHarness.create('/transfers/new');
    element = harness.routeNativeElement as HTMLElement;
    harness.detectChanges();
  };

  const set = (selector: string, value: string, event: string): void => {
    const field = element.querySelector(selector) as HTMLInputElement | HTMLSelectElement;
    field.value = value;
    field.dispatchEvent(new Event(event));
    harness.detectChanges();
  };

  it('propose l’entrepôt vers la boutique et le stock de l’entrepôt', async () => {
    await open();

    expect(element.querySelector('h1')?.textContent).toContain('Nouveau transfert');
    expect(element.querySelector<HTMLSelectElement>('#fromLocationId')?.value).toBe('warehouse-id');
    expect(element.querySelector<HTMLSelectElement>('#toLocationId')?.value).toBe('store-id');
    expect(element.querySelector('#article-0')?.textContent).toContain('Savon noir (40)');
  });

  it('ne propose pas l’entrepôt comme destination à une vendeuse (retour réservé à l’administrateur)', async () => {
    const destinations = (): string[] =>
      Array.from(element.querySelectorAll('#toLocationId option')).map(
        (option) => option.textContent?.trim() ?? '',
      );

    await open('SELLER');

    expect(destinations()).toEqual(['Boutique']);
    expect(element.querySelector<HTMLSelectElement>('#toLocationId')?.value).toBe('store-id');
    expect(element.querySelector('#fromLocationId')?.textContent).toContain('Entrepôt');
    expect(element.querySelector('.back')?.getAttribute('href')).toBe('/stocks');
  });

  it('propose toutes les destinations à l’administrateur', async () => {
    await open();

    expect(element.querySelectorAll('#toLocationId option')).toHaveLength(2);
  });

  it('envoie le transfert manuel, annonce son numéro et revient à l’historique', async () => {
    await open();
    create.mockReturnValue(of({ queued: false, body: { number: 'TRF-0093' } }));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    set('#article-0', 'soap', 'change');
    set('#quantity-0', '6', 'input');

    element.querySelector('form')?.dispatchEvent(new Event('submit'));

    expect(create).toHaveBeenCalledWith({
      fromLocationId: 'warehouse-id',
      toLocationId: 'store-id',
      lines: [{ articleId: 'soap', quantity: 6 }],
      note: null,
    });
    expect(recordReturn).not.toHaveBeenCalled();
    expect(show).toHaveBeenCalledWith('transfers.create.saved', { number: 'TRF-0093' });
    expect(navigate).toHaveBeenCalledWith(['/transfers']);
  });

  it('n’a aucune anomalie d’accessibilité détectable', async () => {
    await open();
    const results = await axe.run(element, {
      runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
      rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
    });

    expect(
      results.violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`),
    ).toEqual([]);
  });
});
