import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { ArticleImportStore } from '../../data-access/article-import-store';
import { TestBed } from '@angular/core/testing';
import { ARTICLE_ID } from './article-form-page.fixtures';
import { FormHarness, mountForm } from './article-form-page.harness';

const buttons = (form: FormHarness): (string | undefined)[] =>
  Array.from(form.element.querySelectorAll('button')).map((button) => button.textContent?.trim());

/** Colonne de droite du formulaire (ART-07) : vrai modèle CSV et vrai parcours d'import. */
describe('ArticleFormPage - import en masse', () => {
  let downloaded: { name: string; content: Blob | null };
  let anchorClick: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    downloaded = { name: '', content: null };
    URL.createObjectURL = vi.fn((content: Blob | MediaSource) => {
      downloaded.content = content as Blob;
      return 'blob:modele';
    });
    URL.revokeObjectURL = vi.fn();
    anchorClick = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      downloaded.name = this.download;
    });
  });

  afterEach(() => anchorClick.mockRestore());

  it('télécharge un modèle CSV', async () => {
    const form = await mountForm();
    form.flushChoices();

    await form.press('Télécharger le modèle');

    expect(downloaded.name).toBe('modele-import-articles.csv');
    expect(downloaded.content?.type).toContain('text/csv');
  });

  it('passe le fichier choisi à la liste, qui fait l’import', async () => {
    const form = await mountForm();
    form.flushChoices();
    const file = new File(['name;type;unit;threshold\n'], 'articles.csv', { type: 'text/csv' });
    const input = form.element.querySelector<HTMLInputElement>('input[type="file"][accept*="csv"]');
    Object.defineProperty(input, 'files', { value: { item: () => file } });

    input?.dispatchEvent(new Event('change'));

    expect(form.navigate).toHaveBeenCalledWith(['/articles']);
    expect(TestBed.inject(ArticleImportStore).take()).toBe(file);
    expect(TestBed.inject(ArticleImportStore).take()).toBeNull();
  });

  it('n’est proposé ni sans la permission d’import, ni en modification', async () => {
    const creation = await mountForm();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    creation.fixture.detectChanges();
    expect(buttons(creation)).not.toContain('Télécharger le modèle');

    TestBed.resetTestingModule();
    const edition = await mountForm(ARTICLE_ID);
    expect(buttons(edition)).not.toContain('Télécharger le modèle');
  });
});
