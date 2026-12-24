import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { onBackOnline } from './back-online';
import { ConnectivityService } from './connectivity-service';

describe('onBackOnline', () => {
  it('should run at each return of the network, never at the start', () => {
    const isOnline = signal(true);
    const action = vi.fn();
    TestBed.configureTestingModule({
      providers: [{ provide: ConnectivityService, useValue: { isOnline } }],
    });

    TestBed.runInInjectionContext(() => onBackOnline(action));
    TestBed.tick();
    isOnline.set(false);
    TestBed.tick();
    expect(action).not.toHaveBeenCalled();

    isOnline.set(true);
    TestBed.tick();
    expect(action).toHaveBeenCalledTimes(1);
  });
});
