import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { By } from '@angular/platform-browser';
import { NEVER, of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SalonForm } from '../../components/salon-form/salon-form';
import { ServiceRecordService } from '../../data-access/service-record-service';
import { ServiceRecordRowRDto, ServicesContextRDto } from '../../data-access/service-models';
import { SalonService } from '../../data-access/service-service';
import { ShootingService } from '../../data-access/shooting-service';
import { ServicesPage } from './services-page';

const FACIAL: ServiceRecordRowRDto = {
  id: 'p2',
  number: 'PRE-0002',
  treatmentName: 'Soin visage éclat',
  time: '10:22',
  customer: 'Hanta',
  products: [
    {
      name: 'Huile de coco vierge',
      quantity: 0.015,
      unit: 'L',
      recipeQuantity: 0.01,
      aboveRecipe: true,
    },
    {
      name: 'Masque argile rose',
      quantity: 1,
      unit: 'u.',
      recipeQuantity: 1,
      aboveRecipe: false,
    },
  ],
  price: 35000,
  sellerName: 'Hanta Rasolofoson',
  paymentMethod: 'MVOLA',
  aboveRecipe: true,
  cancelled: false,
  cancelReason: null,
};

const MANICURE: ServiceRecordRowRDto = {
  id: 'p1',
  number: 'PRE-0001',
  treatmentName: 'Manucure',
  time: '09:05',
  customer: null,
  products: [],
  price: 15000,
  sellerName: 'Hanta Rasolofoson',
  paymentMethod: null,
  aboveRecipe: false,
  cancelled: false,
  cancelReason: null,
};

const contextWith = (today: readonly ServiceRecordRowRDto[]): ServicesContextRDto => ({
  treatments: [],
  products: [],
  today,
});

/** Historique des prestations du jour (SRV-03) : heure, service, cliente et produits consommés de chaque prestation. */
describe('ServicesPage', () => {
  let fixture: ComponentFixture<ServicesPage>;
  let element: HTMLElement;

  const render = async (today: readonly ServiceRecordRowRDto[]): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [ServicesPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
        {
          provide: SalonService,
          useValue: { context: () => of(contextWith(today)) },
        },
        // Sorties shooting (SHO-01) hors sujet ici : une liste vide évite une requête HTTP en attente.
        { provide: ShootingService, useValue: { list: () => of([]) } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    fixture = TestBed.createComponent(ServicesPage);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  const rows = (): string[] =>
    Array.from(element.querySelectorAll('.today li')).map((row) =>
      (row.textContent ?? '').replace(/\s+/g, ' ').trim(),
    );

  it('should title the screen like the menu entry', async () => {
    await render([]);

    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Salon & shooting');
  });

  it("affiche l'heure, le service, la cliente et les produits consommés de chaque prestation", async () => {
    await render([FACIAL, MANICURE]);

    const [facial, manicure] = rows();
    expect(element.querySelector('#today-title')?.textContent).toContain('Mes prestations du jour');
    expect(facial).toContain('Soin visage éclat');
    expect(facial).toContain('10:22 · Hanta');
    expect(facial).toContain('Huile de coco vierge · 0,015 L');
    expect(facial).toContain('Masque argile rose · 1 u.');
    expect(manicure).toContain('09:05 · Cliente non renseignée');
    expect(manicure).toContain('Aucun produit consommé');
    expect(facial).toContain('MVola');
    expect(manicure).toContain('Paiement non saisi');
  });

  it("annonce qu'aucune prestation n'a encore été enregistrée aujourd'hui", async () => {
    await render([]);

    expect(rows()).toEqual(["Aucune prestation enregistrée aujourd'hui."]);
  });

  it("n'enregistre qu'une prestation quand deux envois partent coup sur coup", async () => {
    await render([]);
    const create = vi.spyOn(TestBed.inject(ServiceRecordService), 'create').mockReturnValue(NEVER);
    const form = fixture.debugElement.query(By.directive(SalonForm)).componentInstance as SalonForm;
    const request = { salonServiceId: 'soin', customerName: null, products: [] };

    form.registered.emit(request);
    form.registered.emit(request);

    expect(create).toHaveBeenCalledTimes(1);
  });

  it("ouvre l'onglet Shooting quand l'adresse le demande (lien de la clôture de journée)", async () => {
    await render([]);

    fixture.componentRef.setInput('view', 'shooting');
    await fixture.whenStable();

    const selected = element.querySelector('[role="tab"][aria-selected="true"]');
    expect(selected?.textContent).toContain('Shooting');
  });
});
