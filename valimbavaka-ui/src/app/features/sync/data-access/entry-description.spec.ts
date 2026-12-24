import { OutboxEntry, OutboxMethod } from '../../../core/offline/outbox-models';
import { entryDetail, entryKind, isDayStep, unnamedUnits } from './entry-description';

describe('entry description', () => {
  const entry = (
    method: OutboxMethod,
    url: string,
    extra: Partial<OutboxEntry> = {},
  ): OutboxEntry => ({
    id: 'e1',
    method,
    url,
    body: {},
    createdAt: 1,
    attempts: 0,
    status: 'PENDING',
    ...extra,
  });

  it('should name the kind of each entry from its address', () => {
    expect(entryKind(entry('POST', '/api/v1/sales'))).toBe('sale');
    expect(entryKind(entry('POST', '/api/v1/deliveries/d-1/deliver'))).toBe('deliveryDone');
    expect(entryKind(entry('POST', '/api/v1/days/closing/lock?date=2026-12-23'))).toBe('dayLock');
    expect(entryKind(entry('PUT', '/api/v1/suppliers/s-1'))).toBe('supplier');
    expect(entryKind(entry('POST', '/api/v1/inconnu'))).toBe('other');
  });

  it('should tell a step of the day from an operation of the day', () => {
    expect(isDayStep(entry('POST', '/api/v1/days'))).toBe(true);
    expect(isDayStep(entry('PUT', '/api/v1/days/closing/cash'))).toBe(true);
    expect(isDayStep(entry('POST', '/api/v1/sales'))).toBe(false);
  });

  it('should describe a withdrawal by the person and the amount', () => {
    const body = { beneficiary: 'Le chef', amount: 300000, reason: 'Banque' };
    const withdrawal = entry('POST', '/api/v1/withdrawals', { body });

    expect(entryKind(withdrawal)).toBe('withdrawal');
    expect(entryDetail(withdrawal, [])).toMatch(/^Le chef · 300\s000/);
  });

  it('should describe an expense by its reason and amount', () => {
    const expense = entry('POST', '/api/v1/expenses', { body: { reason: 'Taxi', amount: 5000 } });

    expect(entryDetail(expense, [])).toMatch(/^Taxi · 5\s000/);
  });

  it('should count the units while one of the articles is unknown', () => {
    const lines = [
      { articleId: 'soap', quantity: 2 },
      { articleId: 'oil', quantity: 1 },
    ];
    const sale = entry('POST', '/api/v1/sales', { body: { lines } });
    const soap = { id: 'soap', name: 'Savon' };

    expect(unnamedUnits(sale, [soap])).toBe(3);
    expect(entryDetail(sale, [soap])).toBe('');
    expect(unnamedUnits(sale, [soap, { id: 'oil', name: 'Huile' }])).toBe(0);
    expect(entryDetail(sale, [soap, { id: 'oil', name: 'Huile' }])).toBe('2 × Savon, 1 × Huile');
  });
});
