import { DOCUMENT, NgOptimizedImage } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  IsActiveMatchOptions,
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { KeyRound, LogOut, X } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { filter } from 'rxjs';
import { AvatarInitials } from '../../../shared/components/avatar-initials/avatar-initials';
import { APP_VERSION } from '../../app-version';
import { AuthService } from '../../auth/auth-service';
import { AuthStore } from '../../auth/auth-store';
import { LanguageSwitcher } from '../../i18n/language-switcher';
import { hasSubEntry, visibleSections } from '../menu';
import { TopBar } from '../top-bar/top-bar';
import { UiPreferencesService } from '../ui-preferences-service';
import { Icon } from '../../../shared/components/icon/icon';

/** Largeur sous laquelle le menu devient un tiroir (même seuil que la feuille de style). */
const DRAWER_QUERY = '(max-width: 1023px)';

const ANY_CHILD: IsActiveMatchOptions = {
  paths: 'subset',
  queryParams: 'ignored',
  matrixParams: 'ignored',
  fragment: 'ignored',
};
const EXACT_PATH: IsActiveMatchOptions = { ...ANY_CHILD, paths: 'exact' };

/** Coquille applicative : le menu n'affiche que les modules autorisés par le rôle du compte (AUTH-01). */
@Component({
  selector: 'vvs-main-layout',
  imports: [
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
    NgOptimizedImage,
    TranslatePipe,
    LanguageSwitcher,
    TopBar,
    AvatarInitials,
    Icon,
  ],
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '[class.collapsed]': 'collapsed()',
    '[class.drawer-open]': 'drawerOpen()',
    '(click)': 'onHostClick($event)',
    '(keydown.escape)': 'closeDrawer()',
  },
})
export class MainLayout {
  protected readonly icons = { KeyRound, LogOut, X };
  protected readonly version = APP_VERSION;
  /** « Commissions » ne s'allume pas sur « Commissions calculées », qui a sa propre entrée. */
  protected readonly activeOptions = (route: string): IsActiveMatchOptions =>
    hasSubEntry(route) ? EXACT_PATH : ANY_CHILD;
  private readonly authStore = inject(AuthStore);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly preferences = inject(UiPreferencesService);

  protected readonly user = this.authStore.currentUser;
  protected readonly sections = computed(() =>
    visibleSections((permission) => this.authStore.hasPermission(permission)),
  );
  protected readonly fullName = computed(() => {
    const user = this.user();
    return user ? `${user.firstName} ${user.lastName}` : '';
  });
  protected readonly collapsed = this.preferences.sidebarCollapsed;
  /** Tiroir de navigation (écrans < 1024 px). */
  protected readonly drawerOpen = signal(false);
  private readonly drawerMedia = inject(DOCUMENT).defaultView?.matchMedia?.(DRAWER_QUERY);
  private readonly isDrawer = signal(this.drawerMedia?.matches ?? false);
  protected readonly menuExpanded = computed(() =>
    this.isDrawer() ? this.drawerOpen() : !this.collapsed(),
  );

  constructor() {
    this.followDrawerMedia();
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.drawerOpen.set(false));
  }

  /** Le menu est plus haut que l'écran d'un portable : l'entrée de la page ouverte y reste visible. */
  protected reveal(entry: HTMLElement, active: boolean): void {
    if (active) {
      entry.scrollIntoView?.({ block: 'nearest' });
    }
  }

  /** Un seul bouton, dans la barre du haut : il replie le menu sur ordinateur, ouvre le tiroir en dessous. */
  protected toggleMenu(): void {
    if (this.isDrawer()) {
      this.drawerOpen.update((open) => !open);
      return;
    }
    this.preferences.toggleSidebar();
  }

  protected closeDrawer(): void {
    this.drawerOpen.set(false);
  }

  /** Clic sur le voile du tiroir (décoratif, la fermeture clavier passe par Échap ou le bouton). */
  protected onHostClick(event: MouseEvent): void {
    if (event.target instanceof HTMLElement && event.target.classList.contains('scrim')) {
      this.closeDrawer();
    }
  }

  private followDrawerMedia(): void {
    const update = (event: MediaQueryListEvent): void => this.isDrawer.set(event.matches);
    this.drawerMedia?.addEventListener?.('change', update);
    inject(DestroyRef).onDestroy(() => this.drawerMedia?.removeEventListener?.('change', update));
  }

  protected logout(): void {
    this.authService.logout().subscribe(() => void this.router.navigate(['/login']));
  }
}
