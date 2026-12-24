import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../core/i18n/i18n-testing';
import { Pagination } from './pagination';

@Component({
  imports: [Pagination],
  template: `<vvs-pagination
    [(page)]="page"
    [(size)]="size"
    [total]="total()"
    (changed)="record()"
  />`,
})
class Host {
  readonly page = signal(1);
  readonly size = signal(10);
  readonly total = signal(142);
  readonly loads: string[] = [];

  record(): void {
    this.loads.push(`${this.page()}×${this.size()}`);
  }
}

/** SYS-15 : nombre de lignes par page, sous chaque tableau. */
describe('Pagination', () => {
  let fixture: ComponentFixture<Host>;
  let host: Host;
  let element: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Host],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(Host);
    host = fixture.componentInstance;
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  const select = (): HTMLSelectElement => element.querySelector('select') as HTMLSelectElement;
  const range = (): string => element.querySelector('.range')?.textContent?.trim() ?? '';
  const choose = async (size: string): Promise<void> => {
    select().value = size;
    select().dispatchEvent(new Event('change'));
    await fixture.whenStable();
  };

  it('propose 10, 20, 50 et 100 lignes, la taille en cours choisie, avec un libellé', () => {
    expect(Array.from(select().options).map((option) => option.value)).toEqual([
      '10',
      '20',
      '50',
      '100',
    ]);
    expect(select().value).toBe('10');
    expect(select().labels?.[0].textContent).toContain('Lignes par page');
  });

  it('change le nombre de lignes et prévient l’écran une seule fois', async () => {
    await choose('50');

    expect(range()).toBe('1–50 sur 142');
    expect(host.loads).toEqual(['1×50']);
  });

  it('ouvre la page qui contient la première ligne affichée', async () => {
    host.page.set(8);
    await fixture.whenStable();

    await choose('50');

    expect(range()).toBe('51–100 sur 142');
    expect(host.loads).toEqual(['2×50']);
  });

  it('passe à la page suivante, s’arrête à la dernière', async () => {
    host.page.set(14);
    await fixture.whenStable();
    const next = element.querySelector('[aria-label="Page suivante"]') as HTMLButtonElement;

    next.click();
    await fixture.whenStable();

    expect(range()).toBe('141–142 sur 142');
    expect(next.disabled).toBe(true);
    expect(host.loads).toEqual(['15×10']);
  });

  it('montre la taille de l’écran même si elle n’est pas dans la liste', async () => {
    host.size.set(12);
    await fixture.whenStable();

    expect(select().value).toBe('12');
  });

  it('affiche 0–0 sur 0 pour une liste vide', async () => {
    host.total.set(0);
    await fixture.whenStable();

    expect(range()).toBe('0–0 sur 0');
  });
});
