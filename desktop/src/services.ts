/** The services of andy-local, in the order they start; the last one that answers tells that all are up. */
export const SERVICES = [
  'core',
  'task',
  'alert',
  'note',
  'appointment',
  'project',
  'mail',
  'kafka',
  'graph',
  'ask',
  'invoice',
  'contract',
  'shopping',
] as const;

/** The health endpoints of all services through the gateway. */
export function healthUrls(baseUrl: string): string[] {
  return SERVICES.map((service) => `${baseUrl}/api/andy-${service}/actuator/health`);
}
