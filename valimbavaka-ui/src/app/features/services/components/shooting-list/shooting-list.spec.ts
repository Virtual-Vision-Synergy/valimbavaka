import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ShootingRowItemRDto, ShootingRowRDto } from '../../data-access/service-models';
import { ShootingList } from './shooting-list';

const GOMMAGE: ShootingRowItemRDto = {
  articleId: 'gommage',
  name: 'Gommage café 200 g',
  quantity: 5,
  returned: 0,
  broken: 0,
  lost: 0,
  remaining: 5,
};

const row = (number: string, status: ShootingRowRDto['status']): ShootingRowRDto => ({
  id: `id-${number}`,
  number,
  items: [GOMMAGE],
  takenBy: 'Miora Andria',
  expectedReturn: '2026-11-08T16:00',
  status,
});

/** SHO-02 : bouton « Réintégrer » des sorties encore dehors, réservé à la permission shootings.return. */
describe('ShootingList', () => {
  let fixture: ComponentFixture<ShootingList>;
  let element: HTMLElement;
  let returned: string[];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ShootingList],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(ShootingList);
    fixture.componentRef.setInput('shootings', [
      row('SHO-0041', 'LATE'),
      row('SHO-0042', 'RETURNED'),
    ]);
    returned = [];
    fixture.componentInstance.returned.subscribe((number) => returned.push(number));
    element = fixture.nativeElement as HTMLElement;
  });

  it('propose Réintégrer pour la sortie encore dehors seulement et émet son numéro', () => {
    fixture.detectChanges();

    const buttons = element.querySelectorAll<HTMLButtonElement>('button');
    expect(buttons).toHaveLength(1);
    buttons[0]?.click();

    expect(returned).toEqual(['SHO-0041']);
  });

  it('dit ce qui est rendu, cassé, perdu et encore dehors après un retour partiel (SRV-05)', () => {
    const partial = { ...GOMMAGE, returned: 2, broken: 1, remaining: 2 };
    fixture.componentRef.setInput('shootings', [{ ...row('SHO-0043', 'OUT'), items: [partial] }]);
    fixture.detectChanges();

    const text = (element.textContent ?? '').replace(/\s+/g, ' ');
    expect(text).toContain('Gommage café 200 g : rendu 2, cassé 1, perdu 0 · encore dehors 2');
  });

  it('masque Réintégrer sans la permission de réintégrer', () => {
    fixture.componentRef.setInput('canReturn', false);
    fixture.detectChanges();

    expect(element.querySelectorAll('button')).toHaveLength(0);
    expect(element.textContent).toContain('SHO-0041');
  });

  it('découpe les longues listes, sans pagination pour une courte (SYS-15)', () => {
    fixture.detectChanges();
    expect(element.querySelector('vvs-pagination')).toBeNull();

    fixture.componentRef.setInput(
      'shootings',
      Array.from({ length: 14 }, (_, index) => row(`SHO-01${index + 10}`, 'RETURNED')),
    );
    fixture.detectChanges();

    expect(element.querySelectorAll('.list li')).toHaveLength(10);
    expect(element.querySelector('.range')?.textContent).toContain('1–10 sur 14');
  });
});
