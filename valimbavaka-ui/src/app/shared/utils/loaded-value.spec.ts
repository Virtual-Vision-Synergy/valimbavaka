import { Injector } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { loadedValue } from './loaded-value';

describe('loadedValue', () => {
  it('rend la valeur lue', async () => {
    const injector = TestBed.inject(Injector);
    const resource = rxResource({ stream: () => of('tournée'), injector });
    await expect.poll(() => loadedValue(resource)).toBe('tournée');
  });

  it('rend undefined, sans exception, quand la lecture a échoué', async () => {
    const injector = TestBed.inject(Injector);
    const resource = rxResource({
      stream: () => throwError(() => new Error('réseau coupé')),
      injector,
    });
    await expect.poll(() => resource.error()).toBeDefined();

    expect(() => resource.value()).toThrow();
    expect(loadedValue(resource)).toBeUndefined();
  });
});
