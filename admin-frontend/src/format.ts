const UNITS = [
  { name: 'GiB', size: 1024 ** 3 },
  { name: 'MiB', size: 1024 ** 2 },
  { name: 'KiB', size: 1024 },
] as const;

/** The largest binary unit that divides the size exactly, e.g. 10485760 → "10 MiB"; otherwise bytes. */
export function formatBytes(bytes: number, language: string): string {
  const number = new Intl.NumberFormat(language);
  const unit = UNITS.find(({ size }) => bytes >= size && bytes % size === 0);
  return unit === undefined ? `${number.format(bytes)} B` : `${number.format(bytes / unit.size)} ${unit.name}`;
}

export function formatDateTime(isoDate: string, language: string): string {
  return new Intl.DateTimeFormat(language, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(isoDate));
}
