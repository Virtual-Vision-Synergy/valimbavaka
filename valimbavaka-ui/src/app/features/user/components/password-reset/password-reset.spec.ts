import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { UserService } from '../../data-access/user-service';
import { PasswordReset } from './password-reset';

/** Mot de passe oublié : l'administrateur en donne un provisoire. */
describe('PasswordReset', () => {
  const resetPassword = vi.fn();
  let fixture: ComponentFixture<PasswordReset>;
  let element: HTMLElement;

  beforeEach(async () => {
    resetPassword.mockReset();
    await TestBed.configureTestingModule({
      imports: [PasswordReset],
      providers: [provideTestTranslations(), { provide: UserService, useValue: { resetPassword } }],
    }).compileComponents();
    fixture = TestBed.createComponent(PasswordReset);
    fixture.componentRef.setInput('userId', 'user-2');
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  const input = (): HTMLInputElement => element.querySelector('input') as HTMLInputElement;
  const submit = async (password: string): Promise<void> => {
    input().value = password;
    input().dispatchEvent(new Event('input'));
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    fixture.detectChanges();
  };

  it('enregistre le mot de passe provisoire et vide le champ', async () => {
    const show = vi.spyOn(TestBed.inject(ToastService), 'show');
    resetPassword.mockReturnValue(of(undefined));

    await submit('provisoire-tres-long');

    expect(resetPassword).toHaveBeenCalledWith('user-2', 'provisoire-tres-long');
    expect(show).toHaveBeenCalledWith('user.passwordReset.done');
    expect(input().value).toBe('');
  });

  it('refuse un mot de passe trop court sans appeler le serveur', async () => {
    await submit('court');

    expect(resetPassword).not.toHaveBeenCalled();
    expect(element.querySelector('#temporaryPassword-error')).not.toBeNull();
  });

  it('affiche le refus du serveur', async () => {
    resetPassword.mockReturnValue(throwError(() => new Error('refus')));

    await submit('provisoire-tres-long');

    expect(element.querySelector('[role=alert]')).not.toBeNull();
  });
});
