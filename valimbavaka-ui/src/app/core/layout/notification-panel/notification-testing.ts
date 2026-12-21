import { Provider, signal } from '@angular/core';
import { NotificationService } from './notification-service';

/** Cloche muette, sans appel au serveur : à n'utiliser que dans les tests des écrans qui portent la barre. */
export function provideTestNotifications(): Provider {
  return {
    provide: NotificationService,
    useValue: {
      notifications: signal([]),
      unreadCount: signal(0),
      unavailable: signal(false),
      refresh: () => undefined,
      markAsRead: () => undefined,
      markAllAsRead: () => undefined,
    },
  };
}
