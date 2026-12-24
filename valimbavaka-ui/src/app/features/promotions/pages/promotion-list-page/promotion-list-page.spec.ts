import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { PROMOTION_REFS, buildPromotion, pageOf } from '../../data-access/promotion-testing';
import { PromotionListPage } from './promotion-list-page';

const PROMOTIONS_URL = '/api/v1/promotions';
const ACTIVE = buildPromotion();
const ENDED = buildPromotion({
  id: 'promo-2',
  name: 'Rentrée',
  status: 'ENDED',
  startsOn: '2026-09-01',
  endsOn: '2026-09-30',
});

/** Liste des promotions branchée sur l'API (PRO-04) : filtre par statut serveur, fiche au clic. */
describe('PromotionListPage', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<PromotionListPage>;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  /** Un geste qui relance une requête : on n'attend pas `whenStable()` tant qu'elle n'a pas répondu. */
  const refresh = async (): Promise<void> => {
    fixture.detectChanges();
    await Promise.resolve();
    fixture.detectChanges();
  };

  const nextList = (): TestRequest => httpMock.expectOne((req) => req.url === PROMOTIONS_URL);

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PromotionListPage],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PromotionListPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    httpMock
      .expectOne((req) => req.url.endsWith('/sales-channels'))
      .flush({ ...pageOf([]), items: PROMOTION_REFS.channels });
    httpMock
      .expectOne((req) => req.url.endsWith('/product-ranges'))
      .flush({ ...pageOf([]), items: PROMOTION_REFS.ranges });
    httpMock
      .expectOne('/api/v1/articles/sellable-counts')
      .flush({ total: 7, ranges: [{ rangeId: 'range-zezika', count: 3 }] });
  });

  afterEach(() => httpMock.verify());

  it('propose les gammes du référentiel avec le nombre de produits compté par le serveur', async () => {
    nextList().flush(pageOf([]));
    await settle();

    const options = Array.from(element.querySelectorAll('#promo-scope option')).map((option) =>
      option.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(options).toEqual([
      'Tout le catalogue (7 articles)',
      'Gamme Zezika (3 articles)',
      'Articles précis',
    ]);
  });

  it('affiche les promotions renvoyées par le serveur avec leur statut', async () => {
    const request = nextList();
    expect(request.request.params.has('status')).toBe(false);
    request.flush(pageOf([ACTIVE, ENDED]));
    await settle();

    const titles = Array.from(element.querySelectorAll('vvs-promotion-card h3')).map((title) =>
      title.textContent?.trim(),
    );
    expect(titles).toEqual(['Fête des mères', 'Rentrée']);
    expect(element.querySelector('[data-status="ENDED"]')).not.toBeNull();
  });

  it('demande au serveur les seules promotions terminées quand on choisit ce filtre', async () => {
    nextList().flush(pageOf([ACTIVE, ENDED]));
    await settle();

    Array.from(element.querySelectorAll<HTMLButtonElement>('.chips button'))
      .find((chip) => chip.textContent?.includes('Terminées'))
      ?.click();
    await refresh();

    const request = nextList();
    expect(request.request.params.get('status')).toBe('ENDED');
    expect(request.request.params.get('page')).toBe('1');
    request.flush(pageOf([ENDED]));
    await settle();
    expect(element.querySelectorAll('vvs-promotion-card')).toHaveLength(1);
  });

  it('ouvre la fiche détaillée au clic sur une promotion', async () => {
    nextList().flush(pageOf([ACTIVE, ENDED]));
    await settle();

    element.querySelectorAll<HTMLButtonElement>('vvs-promotion-card button.open')[1]?.click();
    await refresh();

    httpMock.expectOne(`${PROMOTIONS_URL}/promo-2`).flush(ENDED);
    await settle();
    const sheet = element.querySelector('vvs-promotion-detail');
    expect(sheet?.querySelector('h2')?.textContent).toContain('Rentrée');
    expect(
      element.querySelectorAll('vvs-promotion-card button.open')[1]?.getAttribute('aria-pressed'),
    ).toBe('true');
  });

  const fill = (id: string, value: string): void => {
    const input = element.querySelector<HTMLInputElement>(`#${id}`) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };

  const submitForm = (): void => {
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
  };

  const chooseKind = (label: string): void => {
    Array.from(element.querySelectorAll<HTMLElement>('vvs-segmented-control label'))
      .find((option) => option.textContent?.trim() === label)
      ?.querySelector('input')
      ?.click();
  };

  it('n’envoie qu’une création quand on valide deux fois de suite', async () => {
    nextList().flush(pageOf([]));
    await settle();
    fill('promo-name', 'Noël');

    submitForm();
    submitForm();
    await refresh();

    const request = httpMock.expectOne({ method: 'POST', url: PROMOTIONS_URL });
    expect(element.querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(true);
    request.flush(buildPromotion({ name: 'Noël' }));
    await refresh();
    nextList().flush(pageOf([ACTIVE]));
    await settle();
    expect(element.querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(false);
  });

  it.each([
    ['Pourcentage', '0', 'Un pourcentage entre'],
    ['Pourcentage', '120', 'Un pourcentage entre'],
    ['Montant', '0', 'Un montant supérieur à 0'],
    ['Montant', '15.555', 'Un montant supérieur à 0'],
    ['X achetés', '1', 'Un nombre entier d'],
    ['X achetés', '2.5', 'Un nombre entier d'],
  ])('explique et n’envoie pas la valeur refusée : %s %s', async (kind, value, message) => {
    nextList().flush(pageOf([]));
    await settle();
    fill('promo-name', 'Noël');
    chooseKind(kind);
    fill('promo-value', value);

    submitForm();
    await settle();

    httpMock.expectNone({ method: 'POST', url: PROMOTIONS_URL });
    expect(element.querySelector('#promo-value-error')?.textContent).toContain(message);
  });

  it('crée une promotion sur les articles cochés, et en exige au moins un', async () => {
    nextList().flush(pageOf([]));
    await settle();
    fill('promo-name', 'Noël');
    const scope = element.querySelector<HTMLSelectElement>('#promo-scope') as HTMLSelectElement;
    scope.value = 'ARTICLES';
    scope.dispatchEvent(new Event('change'));
    await refresh();
    const search = httpMock.expectOne((req) => req.url === '/api/v1/articles');
    expect(search.request.params.get('type')).toBe('FINISHED');
    expect(search.request.params.get('active')).toBe('true');
    search.flush({
      ...pageOf([]),
      items: [
        { id: 'a1', name: 'Solika 50 ml' },
        { id: 'a2', name: 'Tonic Zezika 120 ml' },
      ],
      totalCount: 2,
    });
    await settle();

    submitForm();
    await settle();
    httpMock.expectNone({ method: 'POST', url: PROMOTIONS_URL });
    expect(element.querySelector('#promo-articles-error')).not.toBeNull();

    element.querySelectorAll<HTMLInputElement>('.results input')[1]?.click();
    await settle();
    submitForm();
    await refresh();

    const request = httpMock.expectOne({ method: 'POST', url: PROMOTIONS_URL });
    expect(request.request.body).toMatchObject({ scope: 'ARTICLES', targetIds: ['a2'] });
    request.flush(buildPromotion({ name: 'Noël' }));
    await refresh();
    nextList().flush(pageOf([ACTIVE]));
    await settle();
  });

  it.each([
    ['Par commande', 'AMOUNT'],
    ['Par article', 'ITEM_AMOUNT'],
  ])('envoie un montant retiré « %s » avec le type %s', async (basis, kind) => {
    nextList().flush(pageOf([]));
    await settle();
    fill('promo-name', 'Noël');
    chooseKind('Montant');
    await settle();
    chooseKind(basis);
    fill('promo-value', '5000');

    submitForm();
    await refresh();

    const request = httpMock.expectOne({ method: 'POST', url: PROMOTIONS_URL });
    expect(request.request.body).toMatchObject({ kind, value: 5000 });
    request.flush(buildPromotion({ name: 'Noël' }));
    await refresh();
    nextList().flush(pageOf([ACTIVE]));
    await settle();
  });

  it('explique et n’envoie pas un nom vide, une fin passée ou une limite décimale', async () => {
    nextList().flush(pageOf([]));
    await settle();
    fill('promo-name', '   ');
    fill('promo-start', '01/01/2020');
    fill('promo-end', '31/01/2020');
    fill('promo-limit', '1.5');

    submitForm();
    await settle();

    httpMock.expectNone({ method: 'POST', url: PROMOTIONS_URL });
    expect(element.querySelector('#promo-name-error')).not.toBeNull();
    expect(element.querySelector('#promo-period-error')?.textContent).toContain('déjà terminée');
    expect(element.querySelector('#promo-limit-error')).not.toBeNull();
  });

  it('affiche l’état vide quand aucune promotion ne correspond', async () => {
    nextList().flush(pageOf([]));
    await settle();

    expect(element.textContent).toContain('Aucune promotion dans ce filtre');
  });

  it('n’affiche pas le formulaire de création sans promotions.create (AUTH-05)', async () => {
    nextList().flush(pageOf([ACTIVE]));
    await settle();
    expect(element.querySelector('vvs-promotion-form')).not.toBeNull();

    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    fixture = TestBed.createComponent(PromotionListPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    httpMock
      .match((req) => !req.url.startsWith(PROMOTIONS_URL))
      .forEach((request) =>
        request.flush(
          request.request.url.endsWith('/sellable-counts') ? { total: 0, ranges: [] } : pageOf([]),
        ),
      );
    nextList().flush(pageOf([ACTIVE]));
    await settle();

    expect(element.textContent).toContain(ACTIVE.name);
    expect(element.querySelector('vvs-promotion-form')).toBeNull();
  });
});
