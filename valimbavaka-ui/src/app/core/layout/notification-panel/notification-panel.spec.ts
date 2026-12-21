import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../i18n/i18n-testing';
import { NotificationPanel } from './notification-panel';
import { NotificationService } from './notification-service';

const STOCK_OUT = {
  id: 'stock:out:savon',
  kind: 'stock',
  messageKey: 'notifications.item.stockOut',
  params: { article: 'Savon coco' },
  route: '/stocks',
  minutesAgo: null,
  read: false,
};

describe('NotificationPanel', () => {
  const service = {
    notifications: signal<unknown[]>([]),
    unreadCount: signal(0),
    unavailable: signal(false),
    refresh: vi.fn(),
    markAsRead: vi.fn(),
    markAllAsRead: vi.fn(),
  };

  async function render(items: unknown[]): Promise<HTMLElement> {
    service.notifications.set(items);
    service.unreadCount.set(items.length);
    await TestBed.configureTestingModule({
      imports: [NotificationPanel],
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        provideTestTranslations(),
        { provide: NotificationService, useValue: service },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(NotificationPanel);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    vi.clearAllMocks();
    service.unavailable.set(false);
  });

  it('recharge à son ouverture et affiche un état vide, sans badge « En construction »', async () => {
    const element = await render([]);

    expect(service.refresh).toHaveBeenCalledOnce();
    expect(element.querySelector('.empty')?.textContent).toContain('Rien à signaler');
    expect(element.textContent).not.toContain('En construction');
    expect(element.querySelector<HTMLButtonElement>('footer button')?.disabled).toBe(true);
  });

  it('le dit quand les notifications ne peuvent pas être lues', async () => {
    service.unavailable.set(true);

    const element = await render([]);

    expect(element.querySelector('.empty')?.textContent).toContain('indisponibles');
  });

  it("affiche la notification sans ancienneté inventée et la marque lue à l'ouverture", async () => {
    const element = await render([STOCK_OUT]);

    expect(element.querySelector('.message')?.textContent).toBe('Rupture : Savon coco');
    expect(element.querySelector('.when')).toBeNull();
    element.querySelector<HTMLAnchorElement>('a.item')?.click();
    expect(service.markAsRead).toHaveBeenCalledWith('stock:out:savon');
  });
});
