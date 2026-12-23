import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { PromotionRDto } from '../../data-access/promotion-models';
import { PROMOTION_REFS, buildPromotion } from '../../data-access/promotion-testing';
import { PromotionDetail } from './promotion-detail';

/** Fiche détaillée d'une promotion (PRO-04), relue sur `GET /api/v1/promotions/{id}`. */
describe('PromotionDetail', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<PromotionDetail>;
  let element: HTMLElement;

  const open = async (
    sheet: PromotionRDto | null,
    articles: readonly { id: string; name: string }[] = [],
    role: 'ADMIN' | 'SELLER' = 'SELLER',
  ): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [PromotionDetail],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PromotionDetail);
    fixture.componentRef.setInput('promotionId', 'promo-1');
    fixture.componentRef.setInput('references', PROMOTION_REFS);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const request = httpMock.expectOne('/api/v1/promotions/promo-1');
    if (sheet) {
      request.flush(sheet);
    } else {
      request.flush(
        { code: 'NOT_FOUND', detail: 'Promotion introuvable' },
        { status: 404, statusText: 'Not Found' },
      );
    }
    if (articles.length) {
      await Promise.resolve();
      fixture.detectChanges();
      httpMock
        .expectOne((req) => req.url === '/api/v1/articles')
        .flush({ items: articles, page: 1, pageSize: 100, totalCount: 3, totalPages: 1 });
    }
    await fixture.whenStable();
    fixture.detectChanges();
  };

  afterEach(() => httpMock.verify());

  it('affiche la remise, le statut, la gamme et les canaux en libellés du référentiel', async () => {
    await open(buildPromotion());

    const text = element.textContent ?? '';
    expect(element.querySelector('h2')?.textContent).toContain('Fête des mères');
    expect(text).toContain('−20 %');
    expect(text).toContain('Active');
    expect(text).toContain('Zezika');
    expect(text).toContain('Facebook');
    expect(text).not.toContain('Boutique');
    expect(text).toContain('52 / 200');
    expect(text).toContain('Aucun (appliquée automatiquement)');
  });

  it('affiche le code, tout le catalogue et une utilisation illimitée', async () => {
    await open(
      buildPromotion({
        code: 'BF25',
        scope: 'ALL',
        targetIds: [],
        usageLimit: null,
        status: 'SCHEDULED',
      }),
    );

    const text = element.textContent ?? '';
    expect(text).toContain('BF25');
    expect(text).toContain('Tout le catalogue');
    expect(text).toContain('illimité');
    expect(text).toContain('Programmée');
  });

  it('nomme les articles ciblés', async () => {
    await open(buildPromotion({ scope: 'ARTICLES', targetIds: ['a1', 'a3'] }), [
      { id: 'a1', name: 'Solika 50 ml' },
      { id: 'a2', name: 'Tonic Zezika 120 ml' },
      { id: 'a3', name: 'Shampoo Botanika 200 ml' },
    ]);

    const text = element.textContent ?? '';
    expect(text).toContain('2 article(s) choisi(s)');
    expect(text).toContain('Solika 50 ml, Shampoo Botanika 200 ml');
    expect(text).not.toContain('Tonic Zezika');
  });

  it('propose de réessayer quand la promotion est introuvable', async () => {
    await open(null);

    expect(element.querySelector('h2')).toBeNull();
    expect(element.querySelector('vvs-list-state')).not.toBeNull();
  });

  const button = (text: string): HTMLButtonElement | undefined =>
    [...element.querySelectorAll('button')].find((item) => item.textContent?.includes(text));

  it('arrête la promotion après confirmation, puis relit la fiche', async () => {
    await open(buildPromotion(), [], 'ADMIN');
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    const stopped = vi.fn();
    fixture.componentInstance.stopped.subscribe(stopped);

    button('Arrêter la promotion')?.click();
    fixture.detectChanges();
    httpMock.expectNone('/api/v1/promotions/promo-1/stop');
    element.querySelector<HTMLButtonElement>('.btn-danger')?.click();
    await vi.waitFor(() =>
      httpMock
        .expectOne('/api/v1/promotions/promo-1/stop')
        .flush(buildPromotion({ status: 'ENDED' })),
    );
    await vi.waitFor(() => expect(stopped).toHaveBeenCalled());
    await vi.waitFor(() => {
      fixture.detectChanges();
      httpMock.expectOne('/api/v1/promotions/promo-1').flush(buildPromotion({ status: 'ENDED' }));
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(show).toHaveBeenCalledWith('promotions.stop.done', { name: 'Fête des mères' });
    expect(button('Arrêter la promotion')).toBeUndefined();
  });

  it('ne propose pas l’arrêt à la vendeuse', async () => {
    await open(buildPromotion());

    expect(button('Arrêter la promotion')).toBeUndefined();
  });
});
