const TENANT_PATH = /^\/t\/([^/]+)(?:\/|$)/;

/** The tenant a path belongs to: every page lives below `/t/<uuid>`. */
export function tenantIdFromPath(pathname: string): string | null {
  return TENANT_PATH.exec(pathname)?.[1] ?? null;
}

/** The router runs with this base, so that all links of a page stay inside the tenant. */
export function tenantBasename(tenantId: string): string {
  return `/t/${tenantId}`;
}

/** Opens a tenant in this tab: the whole app starts anew for it. */
export function openTenant(tenantId: string): void {
  window.location.assign(`${tenantBasename(tenantId)}/`);
}
