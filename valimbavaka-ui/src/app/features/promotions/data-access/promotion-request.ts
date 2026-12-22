import { SaleChannel } from '../../../shared/models/commerce';
import { SellableArticleCountRDto } from '../../article/data-access/article-models';
import { ProductRangeRDto } from '../../referential/data-access/referential-models';
import {
  ARTICLES_SCOPE,
  PromotionCardView,
  PromotionDraft,
  PromotionRDto,
  PromotionReferences,
  PromotionScopeOption,
  PromotionTargetScope,
  PromotionWDto,
} from './promotion-models';

/** Code du canal dans le référentiel `sales_channels` (SYS-05) pour chaque canal de l'interface. */
export const CHANNEL_CODES: Readonly<Record<SaleChannel, string>> = {
  SHOP: 'STORE',
  FACEBOOK: 'FACEBOOK',
  PHONE: 'PHONE',
};

/** Périmètre et cibles envoyés au serveur ; une gamme absente du référentiel ne donne aucune cible (422). */
function toTarget(
  draft: PromotionDraft,
  refs: PromotionReferences,
): { scope: PromotionTargetScope; targetIds: readonly string[] } {
  if (draft.scope === 'ALL') {
    return { scope: 'ALL', targetIds: [] };
  }
  if (draft.scope === ARTICLES_SCOPE) {
    return { scope: 'ARTICLES', targetIds: draft.articleIds };
  }
  const range = refs.ranges.find((item) => item.id === draft.scope);
  return { scope: 'RANGES', targetIds: range ? [range.id] : [] };
}

/** Traduit la saisie du formulaire en `PromotionWDto` (codes de canal → identifiants). */
export function toPromotionWDto(draft: PromotionDraft, refs: PromotionReferences): PromotionWDto {
  const channelCodes = draft.channels.map((channel) => CHANNEL_CODES[channel]);
  return {
    name: draft.name,
    description: null,
    kind: draft.kind,
    value: draft.value,
    code: draft.code,
    ...toTarget(draft, refs),
    startsOn: draft.startsOn,
    endsOn: draft.endsOn,
    channelIds: refs.channels
      .filter((item) => channelCodes.includes(item.code))
      .map((item) => item.id),
    usageLimit: draft.limit,
  };
}

/** Périmètres du formulaire : tout le catalogue puis chaque gamme du référentiel, avec leurs vrais nombres. */
export function toScopes(
  ranges: readonly ProductRangeRDto[],
  counts: SellableArticleCountRDto | null,
): PromotionScopeOption[] {
  const countOf = (rangeId: string): number =>
    counts?.ranges.find((item) => item.rangeId === rangeId)?.count ?? 0;
  return [
    { value: 'ALL', label: null, articleCount: counts?.total ?? null },
    ...ranges.map((range) => ({
      value: range.id,
      label: range.label,
      articleCount: counts ? countOf(range.id) : null,
    })),
  ];
}

/** Carte de la liste. */
export function toCardView(promotion: PromotionRDto): PromotionCardView {
  return {
    id: promotion.id,
    name: promotion.name,
    description: promotion.description ?? '',
    kind: promotion.kind,
    value: promotion.value,
    code: promotion.code,
    startsOn: promotion.startsOn,
    endsOn: promotion.endsOn,
    uses: promotion.usageCount,
    limit: promotion.usageLimit,
  };
}
