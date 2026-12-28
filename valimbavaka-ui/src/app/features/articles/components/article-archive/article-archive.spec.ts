import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ApiError } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { throwError } from 'rxjs';
import { ArticleService } from '../../../article/data-access/article-service';
import { ArticleSheet, toArticleSheet } from '../../data-access/article-sheet';
import { SHEET_RANGES, buildOverview } from '../../data-access/article-sheet-testing';
import { ArticleArchive } from './article-archive';

/** Archivage d'un article (ART-09) : une confirmation, puis `PATCH /api/v1/articles/{id}/status`. */
describe('ArticleArchive', () => {
  let fixture: ComponentFixture<ArticleArchive>;
  let httpMock: HttpTestingController;
  let element: HTMLElement;
  let changed: number;
  const sheet = toArticleSheet(buildOverview(), SHEET_RANGES);
  const url = `/api/v1/articles/${sheet.id}/status`;

  const open = (overrides: Partial<ArticleSheet>): void => {
    TestBed.configureTestingModule({
      imports: [ArticleArchive],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideTestTranslations()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    fixture = TestBed.createComponent(ArticleArchive);
    fixture.componentRef.setInput('article', { ...sheet, ...overrides });
    changed = 0;
    fixture.componentInstance.changed.subscribe(() => changed++);
    fixture.detectChanges();
    element = fixture.nativeElement as HTMLElement;
  };

  const click = (selector: string): void => {
    element.querySelector<HTMLButtonElement>(selector)?.click();
    fixture.detectChanges();
  };

  const lastToast = (): string | undefined =>
    TestBed.inject(ToastService).toasts().at(-1)?.messageKey;

  afterEach(() => httpMock.verify());

  it('should archive an article without stock once confirmed', async () => {
    open({ total: 0 });

    click('.btn-secondary');
    expect(element.querySelector('#confirm-message')?.textContent).toContain('ne se vendra plus');
    expect(element.querySelector('#confirm-message')?.textContent).not.toContain('Il reste');
    click('.btn-primary');

    const request = await vi.waitFor(() => httpMock.expectOne(url));
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ active: false });
    request.flush({});
    await vi.waitFor(() => expect(changed).toBe(1));
    expect(lastToast()).toBe('articles.archive.archived');
  });

  it('should say how much stock is left before archiving', () => {
    open({ total: 12, unit: 'PIECE' });

    click('.btn-secondary');

    expect(element.querySelector('#confirm-message')?.textContent).toContain('Il reste 12 u.');
  });

  it('should send nothing when cancelled', () => {
    open({ total: 0 });

    click('.btn-secondary');
    click('dialog .btn-secondary');

    httpMock.expectNone(url);
    expect(element.querySelector('dialog')).toBeNull();
  });

  it('should bring an archived article back', async () => {
    open({ active: false });

    click('.btn-secondary');
    click('.btn-primary');

    const request = await vi.waitFor(() => httpMock.expectOne(url));
    expect(request.request.body).toEqual({ active: true });
    request.flush({});
    await vi.waitFor(() => expect(lastToast()).toBe('articles.archive.restored'));
  });

  it('should say why the article was not changed', () => {
    open({ total: 0 });
    vi.spyOn(TestBed.inject(ArticleService), 'setActive').mockReturnValue(
      throwError(() => new ApiError(404, 'NOT_FOUND', 'Article introuvable')),
    );

    click('.btn-secondary');
    click('.btn-primary');

    expect(lastToast()).toBe('articles.archive.failed');
    expect(changed).toBe(0);
  });
});
