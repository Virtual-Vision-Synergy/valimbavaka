import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { errorInterceptor } from '../../../../core/http/error-interceptor';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ArticleSelectionBar } from './article-selection-bar';

const RANGES = [
  { id: 'range-1', code: 'BOTANIKA', label: 'Botanika' },
  { id: 'range-2', code: 'ZEZIKA', label: 'Zezika' },
];

/** Actions sur la sélection de la liste : export (ART-08) et changement de gamme (ART-05). */
describe('ArticleSelectionBar', () => {
  let fixture: ComponentFixture<ArticleSelectionBar>;
  let element: HTMLElement;
  let httpMock: HttpTestingController;
  let anchorClick: ReturnType<typeof vi.spyOn>;
  const changed = vi.fn();

  const open = async (ids: string[], role: 'ADMIN' | 'SELLER' = 'ADMIN'): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [ArticleSelectionBar],
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ArticleSelectionBar);
    fixture.componentRef.setInput('selection', new Set(ids));
    fixture.componentRef.setInput('ranges', RANGES);
    fixture.componentInstance.changed.subscribe(changed);
    element = fixture.nativeElement as HTMLElement;
    await settle();
  };

  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const button = (label: string): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll('button')).find(
      (item) => item.textContent?.trim() === label,
    );

  const chooseZezika = async (): Promise<void> => {
    button('Changer de gamme')?.click();
    await settle();
    const select = element.querySelector('select') as HTMLSelectElement;
    select.value = 'range-2';
    select.dispatchEvent(new Event('change'));
    await settle();
    element.querySelector('form')?.dispatchEvent(new Event('submit', { cancelable: true }));
  };

  const toastKeys = (): string[] =>
    TestBed.inject(ToastService)
      .toasts()
      .map((toast) => toast.messageKey);

  beforeEach(() => {
    changed.mockReset();
    URL.createObjectURL = vi.fn(() => 'blob:articles');
    URL.revokeObjectURL = vi.fn();
    anchorClick = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined);
  });

  afterEach(() => {
    httpMock.verify();
    anchorClick.mockRestore();
  });

  it('exporte seulement les articles cochés', async () => {
    await open(['a1', 'a2']);

    button('Exporter la sélection')?.click();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/articles/exportable/export');
    expect(request.request.params.get('ids')).toBe('a1,a2');
    request.flush(new Blob(['xlsx']));
    expect(anchorClick).toHaveBeenCalledTimes(1);
  });

  it('change la gamme de la sélection, le confirme et demande de relire la liste', async () => {
    await open(['a1', 'a2']);
    await chooseZezika();

    const request = httpMock.expectOne('/api/v1/articles/range');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ articleIds: ['a1', 'a2'], rangeId: 'range-2' });
    request.flush({ updated: 1, unchanged: 1 });
    await settle();

    expect(toastKeys()).toContain('articles.rangeChange.done');
    expect(changed).toHaveBeenCalledTimes(1);
    expect(element.querySelector('dialog')).toBeNull();
  });

  it('affiche le motif du refus et garde la sélection', async () => {
    await open(['a1']);
    await chooseZezika();

    httpMock
      .expectOne('/api/v1/articles/range')
      .flush(
        { status: 422, code: 'VALIDATION_FAILED', detail: 'Seul un produit fini a une gamme.' },
        { status: 422, statusText: 'Unprocessable Content' },
      );
    await settle();

    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({
        messageKey: 'articles.rangeChange.failed',
        params: { reason: 'Seul un produit fini a une gamme.' },
      }),
    );
    expect(changed).not.toHaveBeenCalled();
  });

  it('n’envoie rien sans gamme choisie et rend le focus au bouton quand on annule', async () => {
    await open(['a1']);
    document.body.appendChild(element);
    button('Changer de gamme')?.click();
    await settle();

    expect(button('Changer la gamme')?.disabled).toBe(true);
    button('Annuler')?.click();
    await settle();

    expect(element.querySelector('dialog')).toBeNull();
    expect(document.activeElement).toBe(button('Changer de gamme'));
    element.remove();
  });

  it('bloque les deux actions au-delà de 100 articles', async () => {
    await open(Array.from({ length: 101 }, (_, i) => `a${i}`));

    expect(button('Exporter la sélection')?.disabled).toBe(true);
    expect(button('Changer de gamme')?.disabled).toBe(true);
    expect(element.textContent).toContain('100 articles au plus');
  });

  it('ne propose ni export ni changement de gamme à la vendeuse', async () => {
    await open(['a1'], 'SELLER');

    expect(button('Exporter la sélection')).toBeUndefined();
    expect(button('Changer de gamme')).toBeUndefined();
  });
});
