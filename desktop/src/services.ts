/** The health endpoint of andy through the gateway: when it answers, everything is up. */
export function healthUrls(baseUrl: string): string[] {
  return [`${baseUrl}/api/andy/actuator/health`];
}
