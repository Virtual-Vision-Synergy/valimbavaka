import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { ApiError } from '../../../../core/http/problem-detail';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ServiceRecordRowRDto } from '../../data-access/service-models';
import { ServiceRecordRDto } from '../../data-access/service-record-models';
import { ServiceRecordService } from '../../data-access/service-record-service';
import { ServiceDayPanel } from './service-day-panel';

const RECORD: ServiceRecordRDto = {
  id: 'p1',
  number: 'PRE-0001',
  salonServiceId: 's1',
  serviceName: 'Soin visage éclat',
  durationMinutes: 45,
  price: 35000,
  customerName: 'Hanta',
  sellerId: 'u1',
  sellerName: 'Miora Andria',
  salesChannelId: 'c1',
  locationId: 'l1',
  products: [
    {
      articleId: 'huile',
      articleCode: 'ART-0001',
      articleName: 'Huile de coco',
      quantity: 0.15,
      recipeQuantity: 0.015,
      aboveRecipe: true,
    },
    {
      articleId: 'gants',
      articleCode: 'ART-0002',
      articleName: 'Gants',
      quantity: 1,
      recipeQuantity: 0,
      aboveRecipe: true,
    },
  ],
  note: null,
  performedAt: '2026-12-24T08:00:00Z',
  paymentMethod: 'CASH',
  status: 'VALIDATED',
  aboveRecipe: true,
  cancelReason: null,
  cancelledAt: null,
};

const CANCELLED: ServiceRecordRDto = {
  ...RECORD,
  id: 'p2',
  number: 'PRE-0002',
  price: 15000,
  products: [],
  aboveRecipe: false,
  status: 'CANCELLED',
  cancelReason: 'Saisie deux fois',
};

const MINE: ServiceRecordRowRDto = {
  id: 'p1',
  number: 'PRE-0001',
  treatmentName: 'Soin visage éclat',
  time: '11:00',
  customer: 'Hanta',
  products: [
    { name: 'Huile', quantity: 0.15, unit: 'L', recipeQuantity: 0.015, aboveRecipe: true },
  ],
  price: 35000,
  sellerName: 'Miora Andria',
  paymentMethod: 'CASH',
  aboveRecipe: true,
  cancelled: false,
  cancelReason: null,
};

/** SRV-05 : prestations du jour, vues par la vendeuse puis par l'administrateur. */
describe('ServiceDayPanel', () => {
  let fixture: ComponentFixture<ServiceDayPanel>;
  let element: HTMLElement;
  const list = vi.fn();
  const cancel = vi.fn();

  const render = async (role: 'ADMIN' | 'SELLER'): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [ServiceDayPanel],
      providers: [
        provideTestTranslations(),
        { provide: ServiceRecordService, useValue: { list, cancel } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(ServiceDayPanel);
    fixture.componentRef.setInput('mine', [MINE]);
    fixture.componentRef.setInput('products', [
      { id: 'huile', name: 'Huile de coco', unit: 'L', stock: 1 },
    ]);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  const text = (): string => (element.textContent ?? '').replace(/\s+/g, ' ');
  const click = async (selector: string): Promise<void> => {
    element.querySelector<HTMLButtonElement>(selector)?.click();
    await fixture.whenStable();
  };

  beforeEach(() => {
    list.mockReset().mockReturnValue(of({ items: [RECORD, CANCELLED] }));
    cancel.mockReset();
  });

  it('montre à la vendeuse ses prestations, sans annulation ni signalement de recette', async () => {
    await render('SELLER');

    expect(text()).toContain('Mes prestations du jour');
    expect(text()).toContain('Espèces');
    expect(text()).not.toContain('Au-dessus de la recette');
    expect(element.querySelector('button')).toBeNull();
    expect(list).not.toHaveBeenCalled();
  });

  it("signale à l'administrateur la consommation au-dessus de la recette, par vendeuse", async () => {
    await render('ADMIN');

    expect(text()).toContain('PRE-0001 · Miora Andria');
    expect(text()).toContain('Au-dessus de la recette');
    expect(text()).toContain('Huile de coco · 0,15 L (recette : 0,015 L)');
    expect(text()).toContain('(hors recette)');
  });

  it('garde la prestation annulée visible avec son motif, hors du total', async () => {
    await render('ADMIN');

    expect(element.querySelector('header strong')?.textContent).toMatch(/^1 · 35\s000\sAr$/);
    expect(text()).toContain('Motif : Saisie deux fois');
    expect(element.querySelectorAll('.today button')).toHaveLength(1);
  });

  it('annule avec un motif puis relit la liste et prévient la page', async () => {
    cancel.mockReturnValue(of(CANCELLED));
    await render('ADMIN');
    const changed = vi.fn();
    fixture.componentInstance.changed.subscribe(changed);

    await click('.today button');
    const reason = element.querySelector('textarea');
    if (reason) {
      reason.value = '  Saisie deux fois ';
      reason.dispatchEvent(new Event('input'));
    }
    await click('dialog button[type="submit"]');

    expect(cancel).toHaveBeenCalledWith('p1', { reason: 'Saisie deux fois' });
    expect(changed).toHaveBeenCalledTimes(1);
    expect(list).toHaveBeenCalledTimes(2);
    expect(element.querySelector('dialog')).toBeNull();
  });

  it('garde le refus du serveur dans le dialogue quand la journée est clôturée', async () => {
    const detail = 'La journée du 23/12/2026 est déjà clôturée.';
    cancel.mockReturnValue(throwError(() => new ApiError(409, 'CONFLICT', detail)));
    await render('ADMIN');

    await click('.today button');
    const reason = element.querySelector('textarea');
    if (reason) {
      reason.value = 'trop tard';
      reason.dispatchEvent(new Event('input'));
    }
    await click('dialog button[type="submit"]');

    expect(element.querySelector('dialog [role="alert"]')?.textContent).toContain(detail);
  });
});
