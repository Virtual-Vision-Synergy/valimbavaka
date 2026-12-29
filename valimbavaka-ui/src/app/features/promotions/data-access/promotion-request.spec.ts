import { PromotionDraft, PromotionRDto, PromotionReferences } from './promotion-models';
import { toCardView, toPromotionWDto, toScopes } from './promotion-request';

const REFS: PromotionReferences = {
  ranges: [
    { id: 'range-botanika', code: 'BOTANIKA', label: 'Botanika' },
    { id: 'range-zezika', code: 'ZEZIKA', label: 'Zezika' },
  ],
  channels: [
    { id: 'channel-boutique', code: 'STORE', label: 'Boutique' },
    { id: 'channel-facebook', code: 'FACEBOOK', label: 'Facebook' },
    { id: 'channel-telephone', code: 'PHONE', label: 'Téléphone' },
    { id: 'channel-livraison', code: 'DELIVERY', label: 'Livraison' },
  ],
};

const DRAFT: PromotionDraft = {
  name: 'Octobre rose',
  kind: 'PERCENT',
  value: 15,
  code: 'ROSE15',
  scope: 'range-botanika',
  articleIds: [],
  startsOn: '2026-11-09',
  endsOn: '2026-12-09',
  channels: ['SHOP', 'PHONE'],
  limit: 100,
};

describe('toPromotionWDto', () => {
  it('cible la gamme choisie et traduit les canaux en identifiants du référentiel', () => {
    const body = toPromotionWDto(DRAFT, REFS);

    expect(body.scope).toBe('RANGES');
    expect(body.targetIds).toEqual(['range-botanika']);
    expect(body.channelIds).toEqual(['channel-boutique', 'channel-telephone']);
    expect(body.usageLimit).toBe(100);
    expect(body.code).toBe('ROSE15');
  });

  it('envoie le canal des commandes à livrer (PRO-05)', () => {
    const body = toPromotionWDto({ ...DRAFT, channels: ['DELIVERY'] }, REFS);

    expect(body.channelIds).toEqual(['channel-livraison']);
  });

  it("n'envoie aucune cible pour tout le catalogue", () => {
    const body = toPromotionWDto({ ...DRAFT, scope: 'ALL', code: null }, REFS);

    expect(body.scope).toBe('ALL');
    expect(body.targetIds).toEqual([]);
    expect(body.code).toBeNull();
  });

  it('cible les articles choisis', () => {
    const body = toPromotionWDto(
      { ...DRAFT, scope: 'ARTICLES', articleIds: ['article-1', 'article-2'] },
      REFS,
    );

    expect(body.scope).toBe('ARTICLES');
    expect(body.targetIds).toEqual(['article-1', 'article-2']);
  });

  it("n'envoie pas de cible inconnue quand la gamme manque au référentiel (le serveur répond 422)", () => {
    const body = toPromotionWDto({ ...DRAFT, scope: 'range-solika' }, REFS);

    expect(body.scope).toBe('RANGES');
    expect(body.targetIds).toEqual([]);
  });
});

describe('toScopes', () => {
  it('reprend les gammes du référentiel avec les nombres du serveur, zéro pour une gamme vide', () => {
    const counts = { total: 5, ranges: [{ rangeId: 'range-botanika', count: 4 }] };

    expect(toScopes(REFS.ranges, counts)).toEqual([
      { value: 'ALL', label: null, articleCount: 5 },
      { value: 'range-botanika', label: 'Botanika', articleCount: 4 },
      { value: 'range-zezika', label: 'Zezika', articleCount: 0 },
    ]);
  });

  it('n’invente aucun nombre quand le compte n’a pas pu être lu', () => {
    expect(toScopes(REFS.ranges, null).map((scope) => scope.articleCount)).toEqual([
      null,
      null,
      null,
    ]);
  });
});

describe('toCardView', () => {
  it('affiche le compteur et la limite de la promotion créée', () => {
    const created: PromotionRDto = {
      id: 'promo-1',
      name: 'Octobre rose',
      description: null,
      kind: 'PERCENT',
      value: 15,
      code: 'ROSE15',
      scope: 'RANGES',
      targetIds: ['range-botanika'],
      startsOn: '2026-11-09',
      endsOn: '2026-12-09',
      channelIds: ['channel-boutique'],
      usageLimit: 100,
      usageCount: 0,
      status: 'SCHEDULED',
      createdAt: '2026-11-08T06:00:00Z',
      updatedAt: '2026-11-08T06:00:00Z',
      version: 0,
    };

    expect(toCardView(created)).toMatchObject({
      description: '',
      uses: 0,
      limit: 100,
    });
  });
});
