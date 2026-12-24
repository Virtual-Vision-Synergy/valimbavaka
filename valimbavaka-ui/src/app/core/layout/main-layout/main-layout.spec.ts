import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { AuthStore } from '../../auth/auth-store';
import { provideTestTranslations } from '../../i18n/i18n-testing';
import { buildUser } from '../../auth/auth-testing';
import { provideTestNotifications } from '../notification-panel/notification-testing';
import { MainLayout } from './main-layout';

describe('MainLayout', () => {
  async function render(role: 'ADMIN' | 'SELLER' | 'DELIVERY_DRIVER'): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [MainLayout],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTestTranslations(),
        provideTestNotifications(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    const fixture = TestBed.createComponent(MainLayout);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const navText = (element: HTMLElement): string =>
    element.querySelector('nav[aria-label="Navigation principale"]')?.textContent ?? '';

  it('should show every module including users to the administrator', async () => {
    const element = await render('ADMIN');

    expect(navText(element)).toContain('Utilisateurs');
    expect(navText(element)).toContain('Production');
    expect(element.querySelector('main')).not.toBeNull();
  });

  it('should hide users but show deliveries to a seller (LIV-01)', async () => {
    const element = await render('SELLER');

    expect(navText(element)).toContain('Ventes');
    expect(navText(element)).toContain('Livraisons');
    expect(navText(element)).not.toContain('Utilisateurs');
  });

  it('should show only the dashboard and deliveries to a delivery driver', async () => {
    const element = await render('DELIVERY_DRIVER');

    expect(navText(element)).toContain('Livraisons');
    expect(navText(element)).toContain('Tableau de bord');
    expect(navText(element)).not.toContain('Ventes');
    expect(navText(element)).not.toContain('Utilisateurs');
  });

  it('should collapse and expand the menu from the single button of the top bar', async () => {
    const element = await render('ADMIN');
    const toggles = element.querySelectorAll<HTMLButtonElement>('.menu-toggle');
    const before = toggles[0]?.getAttribute('aria-expanded');

    toggles[0]?.click();
    await TestBed.inject(ApplicationRef).whenStable();

    expect(toggles).toHaveLength(1);
    expect(toggles[0].getAttribute('aria-controls')).toBe('main-menu');
    expect(toggles[0].getAttribute('aria-expanded')).not.toBe(before);
  });

  it('should scroll the menu to the entry of the opened page', async () => {
    const element = await render('ADMIN');
    TestBed.inject(Router).resetConfig([{ path: 'users', children: [] }]);
    const entry = element.querySelector<HTMLElement>('a.nav-link[href="/users"]') as HTMLElement;
    const scroll = vi.fn();
    entry.scrollIntoView = scroll;

    await TestBed.inject(Router).navigateByUrl('/users');
    await TestBed.inject(ApplicationRef).whenStable();

    expect(entry.getAttribute('aria-current')).toBe('page');
    expect(scroll).toHaveBeenCalledWith({ block: 'nearest' });
  });

  it('should keep a logout button in the top bar that ends the session', async () => {
    const element = await render('SELLER');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const button = element.querySelector<HTMLButtonElement>('header.bar button.logout');

    button?.click();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/logout').flush(null);

    expect(button?.getAttribute('aria-label')).toBe('Déconnexion');
    expect(TestBed.inject(AuthStore).isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('should display the name and the role label of the signed in user with a logout button', async () => {
    const element = await render('SELLER');

    expect(element.textContent).toContain('Hanta Rasolofoson');
    expect(element.textContent).toContain('Vendeuse');
    expect(element.querySelector('button.logout')?.textContent).toContain('Déconnexion');
    TestBed.inject(HttpTestingController).verify();
  });

  it('should link the administrator to the full journal from the top bar', async () => {
    const element = await render('ADMIN');

    const link = element.querySelector<HTMLAnchorElement>('header.bar a.journal-link');
    expect(link?.getAttribute('href')).toBe('/journal');
    expect(link?.getAttribute('aria-label')).toBe('Journal');
  });

  it('should not offer the journal link in the top bar to a seller', async () => {
    const element = await render('SELLER');

    expect(element.querySelector('header.bar a.journal-link')).toBeNull();
  });

  it('should link to the change of password from the account block (AUTH-05)', async () => {
    const element = await render('SELLER');

    expect(element.querySelector('.password-link')?.getAttribute('href')).toBe('/password');
  });
});
