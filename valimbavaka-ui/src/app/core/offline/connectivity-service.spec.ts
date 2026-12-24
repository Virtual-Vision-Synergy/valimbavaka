import { TestBed } from '@angular/core/testing';
import { ConnectivityService, SERVER_ON_DEVICE } from './connectivity-service';

describe('ConnectivityService', () => {
  const create = (serverOnDevice: boolean): ConnectivityService => {
    TestBed.configureTestingModule({
      providers: [{ provide: SERVER_ON_DEVICE, useValue: serverOnDevice }],
    });
    return TestBed.inject(ConnectivityService);
  };

  it('should follow the browser online and offline events', () => {
    const sut = create(false);

    window.dispatchEvent(new Event('offline'));
    const afterOffline = sut.isOnline();
    window.dispatchEvent(new Event('online'));

    expect(afterOffline).toBe(false);
    expect(sut.isOnline()).toBe(true);
  });

  it('should stay online without Wi-Fi when the server runs on the computer itself', () => {
    const sut = create(true);

    window.dispatchEvent(new Event('offline'));

    expect(sut.isOnline()).toBe(true);
  });

  it('should recognise the local address of the shop computer', () => {
    // jsdom sert la page depuis http://localhost.
    expect(TestBed.inject(SERVER_ON_DEVICE)).toBe(true);
  });
});
