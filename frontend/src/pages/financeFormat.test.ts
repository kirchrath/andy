import { describe, expect, it } from 'vitest';

import { compact, formatDate, formatMoney, todayIso, toNumber, toOptional } from './financeFormat';

describe('financeFormat', () => {
  it('that today should result into the local day as an iso date', () => {
    expect(todayIso(new Date(2026, 0, 5, 23, 30))).toBe('2026-01-05');
    expect(todayIso()).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('that a day should result into the date of the language and anything else into itself', () => {
    expect(formatDate('2026-11-30', 'de')).toBe('30.11.2026');
    expect(formatDate('soon', 'de')).toBe('soon');
  });

  it('that an amount should result into a currency, a plain number or the unknown code', () => {
    expect(formatMoney(59.9, 'EUR', 'de')).toBe('59,90 €');
    expect(formatMoney(59.9, undefined, 'de')).toBe('59,90');
    expect(formatMoney(59.9, 'euro', 'de')).toBe('59,90 euro');
  });

  it('that text should result into a number or nothing', () => {
    expect(toNumber(' 12.5 ')).toBe(12.5);
    expect(toNumber('')).toBeUndefined();
    expect(toNumber('abc')).toBeUndefined();
  });

  it('that text should result into a trimmed value or nothing', () => {
    expect(toOptional(' a ')).toBe('a');
    expect(toOptional('  ')).toBeUndefined();
  });

  it('that values should result into those that are set', () => {
    expect(compact<{ a: string; b: number }>({ a: undefined, b: 0 })).toEqual({ b: 0 });
  });
});
