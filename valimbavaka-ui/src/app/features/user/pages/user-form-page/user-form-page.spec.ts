import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { RoleService } from '../../data-access/role-service';
import { SalesChannelService } from '../../data-access/sales-channel-service';
import { UserService } from '../../data-access/user-service';
import { UserFormPage } from './user-form-page';

/** Formulaire de compte (AUTH-03, SYS-16) : textes traduits, champs obligatoires et mot de passe provisoire. */
describe('UserFormPage', () => {
  let fixture: ComponentFixture<UserFormPage>;
  let element: HTMLElement;
  const create = vi.fn();

  beforeEach(async () => {
    create.mockReset().mockReturnValue(of({}));
    await TestBed.configureTestingModule({
      imports: [UserFormPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: UserService, useValue: { create } },
        {
          provide: RoleService,
          useValue: { listAll: () => of([{ id: 'r3', name: 'DELIVERY_DRIVER', description: '' }]) },
        },
        { provide: SalesChannelService, useValue: { listAll: () => of([]) } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(UserFormPage);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  });

  const fill = (id: string, value: string): void => {
    const field = element.querySelector(`#${id}`) as HTMLInputElement | HTMLSelectElement;
    field.value = value;
    field.dispatchEvent(new Event(field instanceof HTMLSelectElement ? 'change' : 'input'));
  };

  const submit = async (): Promise<void> => {
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };

  it('should say how long the provisional password must be before any mistake', () => {
    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Nouvel utilisateur');
    expect(element.querySelector('label[for="password"]')?.textContent).toContain('*');
    expect(element.querySelector('#password-hint')?.textContent).toContain(
      'Au moins 15 caractères',
    );
  });

  it('should name each missing field and send nothing', async () => {
    await submit();

    expect(create).not.toHaveBeenCalled();
    expect(element.textContent).toContain('Le nom est obligatoire');
    expect(element.textContent).toContain('Le rôle est obligatoire.');
  });

  it('should create the account with the password typed by the administrator', async () => {
    fill('lastName', 'Rabe');
    fill('firstName', 'Solo');
    fill('email', 'solo@exemple.mg');
    fill('password', 'provisoire-2026-solo');
    fill('roleId', 'r3');
    await fixture.whenStable();

    await submit();

    expect(create).toHaveBeenCalledWith(
      expect.objectContaining({ email: 'solo@exemple.mg', password: 'provisoire-2026-solo' }),
    );
  });
});
