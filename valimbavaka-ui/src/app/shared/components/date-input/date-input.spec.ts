import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, Validators } from '@angular/forms';
import { provideTestTranslations } from '../../../core/i18n/i18n-testing';
import { DateInput } from './date-input';

/** Champ date commun : on voit et on tape JJ/MM/AAAA, l'application reçoit AAAA-MM-JJ. */
describe('DateInput', () => {
  let fixture: ComponentFixture<DateInput>;
  let chosen: string[];

  const host = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const field = (): HTMLInputElement =>
    host().querySelector<HTMLInputElement>('input[type="text"]') as HTMLInputElement;
  const type = async (text: string): Promise<void> => {
    field().value = text;
    field().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  };
  const leave = async (): Promise<void> => {
    field().dispatchEvent(new Event('blur'));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    chosen = [];
    await TestBed.configureTestingModule({
      imports: [DateInput],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(DateInput);
    fixture.componentRef.setInput('value', '2026-12-23');
    fixture.componentInstance.valueChange.subscribe((value) => chosen.push(value));
    await fixture.whenStable();
  });

  it('affiche la date en JJ/MM/AAAA', () => {
    expect(field().value).toBe('23/12/2026');
  });

  it('pose les barres pendant la frappe et prend la date dès qu’elle est complète', async () => {
    await type('2412');
    expect(field().value).toBe('24/12');
    expect(chosen).toEqual([]);

    await type('24/122026');

    expect(field().value).toBe('24/12/2026');
    expect(chosen).toEqual(['2026-12-24']);
  });

  it('complète une date courte en quittant le champ', async () => {
    await type('1/2/2027');
    await leave();

    expect(field().value).toBe('01/02/2027');
    expect(chosen).toEqual(['2027-02-01']);
  });

  it('garde une date impossible à l’écran, explique le format et ne transmet rien', async () => {
    await type('31/02/2026');
    await leave();

    expect(field().value).toBe('31/02/2026');
    expect(field().getAttribute('aria-invalid')).toBe('true');
    expect(host().querySelector('.field-error')?.textContent).toContain('JJ/MM/AAAA');
    expect(chosen).toEqual([]);
  });

  it('transmet une valeur vide quand le champ est vidé, et rien quand on le traverse', async () => {
    await leave();
    expect(chosen).toEqual([]);

    await type('');
    await leave();
    expect(chosen).toEqual(['']);
  });

  it('reprend la date affichée quand on la vide sur une page qui montre toujours un jour (VTE-17)', async () => {
    fixture.componentRef.setInput('keepDate', true);
    await type('');
    await leave();
    expect(field().value).toBe('23/12/2026');

    // Vidé puis quitté d'un seul coup, avant tout nouvel affichage.
    field().value = '';
    field().dispatchEvent(new Event('input'));
    await leave();
    expect(field().value).toBe('23/12/2026');

    const calendar = host().querySelector<HTMLInputElement>(
      'input[type="date"]',
    ) as HTMLInputElement;
    calendar.value = '';
    calendar.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(field().value).toBe('23/12/2026');
    expect(calendar.value).toBe('2026-12-23');
    expect(chosen).toEqual([]);
  });

  it('reprend la date choisie dans le calendrier du navigateur', async () => {
    const calendar = host().querySelector<HTMLInputElement>('input[type="date"]');
    if (calendar) {
      calendar.value = '2026-12-31';
      calendar.dispatchEvent(new Event('change'));
    }
    await fixture.whenStable();

    expect(field().value).toBe('31/12/2026');
    expect(chosen).toEqual(['2026-12-31']);
  });

  it('rend un formulaire invalide tant que la date est impossible, puis valide', async () => {
    const control = new FormControl('2026-12-23', {
      nonNullable: true,
      validators: Validators.required,
    });
    fixture.componentInstance.writeValue(control.value);
    fixture.componentInstance.registerOnChange((value) => control.setValue(value));

    await type('31/02/2026');
    await leave();
    expect(control.valid).toBe(false);

    await type('23/12/2026');
    expect(control.value).toBe('2026-12-23');
    expect(control.valid).toBe(true);
  });
});
