const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;

/** Today as `yyyy-mm-dd` in the local time zone. */
export function todayIso(now: Date = new Date()): string {
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${String(now.getFullYear())}-${month}-${day}`;
}

/** A calendar day (`yyyy-mm-dd`) in the language of the reader; anything else is returned as it is. */
export function formatDate(isoDate: string, locale: string): string {
  const match = ISO_DATE.exec(isoDate);
  if (match === null) {
    return isoDate;
  }
  const day = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return new Intl.DateTimeFormat(locale, { dateStyle: 'medium' }).format(day);
}

/** An amount with its currency, e.g. `59,90 €`; without a currency only the number. */
export function formatMoney(amount: number, currency: string | undefined, locale: string): string {
  if (currency === undefined) {
    return new Intl.NumberFormat(locale, { minimumFractionDigits: 2 }).format(amount);
  }
  try {
    return new Intl.NumberFormat(locale, { style: 'currency', currency }).format(amount);
  } catch {
    return `${new Intl.NumberFormat(locale, { minimumFractionDigits: 2 }).format(amount)} ${currency}`;
  }
}

/** The number in an input; empty or invalid text is no number. */
export function toNumber(text: string): number | undefined {
  const trimmed = text.trim();
  if (trimmed === '') {
    return undefined;
  }
  const value = Number(trimmed);
  return Number.isFinite(value) ? value : undefined;
}

/** The text of an optional field: empty text is no value. */
export function toOptional(text: string): string | undefined {
  const trimmed = text.trim();
  return trimmed === '' ? undefined : trimmed;
}

/** The given values without those that are `undefined`: optional fields are left out of a request. */
export function compact<T extends object>(values: { [K in keyof T]?: T[K] | undefined }): Partial<T> {
  return Object.fromEntries(Object.entries(values).filter(([, value]) => value !== undefined)) as Partial<T>;
}
