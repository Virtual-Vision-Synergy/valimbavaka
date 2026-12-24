import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ApiError } from '../../../../core/http/problem-detail';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ShootingRowRDto } from '../../data-access/service-models';
import { ShootingService } from '../../data-access/shooting-service';
import { ShootingReturnDialog, ShootingReturned } from './shooting-return-dialog';

const item = (articleId: string, name: string, remaining: number) => ({
  articleId,
  name,
  quantity: 5,
  returned: 5 - remaining,
  broken: 0,
  lost: 0,
  remaining,
});

const SHOOTING: ShootingRowRDto = {
  id: 'sho-1',
  number: 'SHO-0042',
  items: [item('gommage', 'Gommage café', 5), item('savon', 'Savon noir', 0)],
  takenBy: 'Miora Andria',
  expectedReturn: '2026-12-24T16:00',
  status: 'OUT',
};

/** SRV-05 : retour d'une sortie shooting, article par article. */
describe('ShootingReturnDialog', () => {
  let fixture: ComponentFixture<ShootingReturnDialog>;
  let element: HTMLElement;
  let confirmed: ShootingReturned[];
  const returnShooting = vi.fn();

  beforeEach(async () => {
    returnShooting.mockReset().mockReturnValue(of({ queued: false, body: null }));
    await TestBed.configureTestingModule({
      imports: [ShootingReturnDialog],
      providers: [
        provideTestTranslations(),
        { provide: ShootingService, useValue: { returnShooting } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(ShootingReturnDialog);
    fixture.componentRef.setInput('shooting', SHOOTING);
    confirmed = [];
    fixture.componentInstance.confirmed.subscribe((result) => confirmed.push(result));
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  });

  const values = (): string[] =>
    Array.from(element.querySelectorAll('input')).map((field) => field.value);

  /** 0 = rendu, 1 = cassé, 2 = perdu. */
  const type = async (index: number, value: string): Promise<void> => {
    const field = element.querySelectorAll('input')[index];
    field.value = value;
    field.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  };

  const submit = async (): Promise<void> => {
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };

  it('propose tout en rendu, sans les articles déjà revenus', async () => {
    expect(values()).toEqual(['5', '0', '0']);
    expect(element.textContent).not.toContain('Savon noir');

    await submit();

    expect(returnShooting).toHaveBeenCalledWith('sho-1', {
      items: [{ articleId: 'gommage', returned: 5, broken: 0, lost: 0 }],
    });
    expect(confirmed).toEqual([{ queued: false, settled: true }]);
  });

  it('retire du rendu ce qui est saisi en cassé et en perdu', async () => {
    await type(1, '1');
    await type(2, '1');

    expect(values()).toEqual(['3', '1', '1']);
  });

  it('laisse dehors ce qui manque après une quantité rendue tapée à la main', async () => {
    await type(0, '2');
    await type(1, '1');

    expect(values()).toEqual(['2', '1', '0']);
    expect(element.textContent).toContain('Reste dehors : 2');
    await submit();
    expect(confirmed).toEqual([{ queued: false, settled: false }]);
  });

  it('bloque un total supérieur à ce qui est dehors', async () => {
    await type(0, '5');
    await type(1, '1');
    await submit();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('dépasse');
    expect(returnShooting).not.toHaveBeenCalled();
  });

  it('bloque un retour vide et remplace une saisie négative ou illisible par 0', async () => {
    await type(1, '-2');
    await type(2, 'abc');
    await type(0, '0');
    await submit();

    expect(values()).toEqual(['0', '0', '0']);
    expect(returnShooting).not.toHaveBeenCalled();
  });

  it('garde le refus du serveur et la saisie dans le dialogue', async () => {
    returnShooting.mockReturnValue(
      throwError(() => new ApiError(409, 'CONFLICT', 'Déjà réintégrée.')),
    );
    await type(1, '1');
    await submit();

    expect(element.querySelector('.failure')?.textContent).toContain('Déjà réintégrée.');
    expect(values()).toEqual(['4', '1', '0']);
    expect(confirmed).toEqual([]);
  });
});
