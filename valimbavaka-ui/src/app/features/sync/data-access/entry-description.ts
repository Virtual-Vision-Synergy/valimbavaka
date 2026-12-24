import { EntrySummary, OutboxEntry } from '../../../core/offline/outbox-models';
import { formatAriary } from '../../../shared/pipes/ariary-pipe';

/** Nature d'une saisie, traduite par `sync.kind.<nature>`. */
const KINDS: readonly (readonly [method: string, path: RegExp, kind: string])[] = [
  ['POST', /^\/sales$/, 'sale'],
  ['POST', /^\/expenses$/, 'expense'],
  ['POST', /^\/expenses\/[^/]+\/cancellation$/, 'expenseCancellation'],
  ['*', /^\/withdrawals/, 'withdrawal'],
  ['POST', /^\/invoices\/[^/]+\/credit-note$/, 'creditNote'],
  ['POST', /^\/deliveries$/, 'delivery'],
  ['POST', /^\/deliveries\/[^/]+\/deliver$/, 'deliveryDone'],
  ['POST', /^\/deliveries\/[^/]+\/failure$/, 'deliveryFailure'],
  ['POST', /^\/deliveries\/[^/]+\/undo$/, 'deliveryUndo'],
  ['*', /^\/deliveries/, 'deliveryChange'],
  ['*', /^\/service-records/, 'serviceRecord'],
  ['POST', /^\/days$/, 'dayOpening'],
  ['PUT', /^\/days\/closing\/counts$/, 'dayCounts'],
  ['PUT', /^\/days\/closing\/cash$/, 'dayCash'],
  ['POST', /^\/days\/closing\/lock$/, 'dayLock'],
  ['POST', /^\/transfers\/returns$/, 'stockReturn'],
  ['*', /^\/transfers/, 'transfer'],
  ['*', /^\/stocks\/receipts/, 'receipt'],
  ['*', /^\/stocks\/restock-orders/, 'restockOrder'],
  ['*', /^\/inventories/, 'inventory'],
  ['*', /^\/production/, 'production'],
  ['*', /^\/shootings/, 'shooting'],
  ['*', /^\/promotions/, 'promotion'],
  ['*', /^\/articles/, 'article'],
  ['*', /^\/suppliers/, 'supplier'],
  ['*', /^\/users/, 'user'],
  ['*', /^\/salon-services/, 'salonService'],
  ['*', /^\/commission/, 'commission'],
  ['*', /^\/sync\/discards$/, 'discardTrace'],
];

const API_PREFIX = /^\/api\/v1/;
/** Champs d'un corps qui disent de quoi il s'agit, du plus parlant au moins parlant. */
const LABEL_FIELDS = ['customerName', 'name', 'beneficiary', 'reason', 'note'] as const;
const DAY_STEP = /^\/api\/v1\/days(\/|$)/;

/** Article d'une vente tel que la page le lit au serveur, quand la saisie ne porte pas ses libellés. */
export interface KnownArticle {
  readonly id: string;
  readonly name: string;
}

export function entryKind(entry: OutboxEntry): string {
  const path = pathOf(entry).replace(API_PREFIX, '');
  const found = KINDS.find(
    ([method, pattern]) => (method === '*' || method === entry.method) && pattern.test(path),
  );
  return found?.[2] ?? 'other';
}

/** Ouverture, comptage ou clôture : l'étape d'un autre jour se refait, elle ne se compte pas aujourd'hui. */
export function isDayStep(entry: OutboxEntry): boolean {
  return DAY_STEP.test(pathOf(entry));
}

/** Contenu lisible, ex. « 2 × Savon coco, 1 × Huile · 24 000 Ar » ; vide si la saisie n'en dit rien. */
export function entryDetail(entry: OutboxEntry, articles: readonly KnownArticle[]): string {
  const body = asRecord(entry.body);
  const lines = entry.summary?.lines ?? knownLines(body, articles);
  const label = LABEL_FIELDS.map((field) => body[field]).find(isText);
  const amount = entry.summary?.amount ?? body['amount'];
  return [
    label ?? '',
    lines.map((line) => `${line.quantity} × ${line.name}`).join(', '),
    typeof amount === 'number' ? formatAriary(amount) : '',
  ]
    .filter((part) => part !== '')
    .join(' · ');
}

/** Nombre d'unités d'une saisie dont les articles restent inconnus (hors ligne) ; 0 s'il n'y en a pas. */
export function unnamedUnits(entry: OutboxEntry, articles: readonly KnownArticle[]): number {
  const body = asRecord(entry.body);
  if (entry.summary?.lines || knownLines(body, articles).length > 0) {
    return 0;
  }
  return bodyLines(body).reduce((total, line) => total + line.quantity, 0);
}

function knownLines(
  body: Record<string, unknown>,
  articles: readonly KnownArticle[],
): NonNullable<EntrySummary['lines']> {
  const lines = bodyLines(body).map(({ articleId, quantity }) => ({
    name: articles.find((article) => article.id === articleId)?.name,
    quantity,
  }));
  return lines.every((line) => line.name !== undefined)
    ? lines.map((line) => ({ name: line.name ?? '', quantity: line.quantity }))
    : [];
}

function bodyLines(
  body: Record<string, unknown>,
): readonly { articleId: string; quantity: number }[] {
  const lines = Array.isArray(body['lines']) ? body['lines'] : [];
  return lines
    .map((line) => asRecord(line))
    .filter((line) => isText(line['articleId']) && typeof line['quantity'] === 'number')
    .map((line) => ({
      articleId: String(line['articleId']),
      quantity: Number(line['quantity']),
    }));
}

function pathOf(entry: OutboxEntry): string {
  return entry.url.split(/[?#]/)[0];
}

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null ? (value as Record<string, unknown>) : {};
}

function isText(value: unknown): value is string {
  return typeof value === 'string' && value.trim() !== '';
}
