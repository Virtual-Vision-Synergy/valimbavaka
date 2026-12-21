import { afterEach, describe, expect, it, vi } from 'vitest';
import { newUuid } from './uuid';

const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

describe('newUuid', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('donne un UUID v4 différent à chaque appel', () => {
    expect(newUuid()).toMatch(UUID_V4);
    expect(newUuid()).not.toBe(newUuid());
  });

  it('marche aussi sans randomUUID (application ouverte en HTTP depuis un téléphone)', () => {
    const { crypto } = globalThis;
    vi.stubGlobal('crypto', {
      getRandomValues: (bytes: Uint8Array<ArrayBuffer>) => crypto.getRandomValues(bytes),
    });

    expect(newUuid()).toMatch(UUID_V4);
  });
});
