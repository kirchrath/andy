export const PATHS = {
  tenants: '/',
  newTenant: '/tenants/new',
  tenant: '/tenants/:id',
} as const;

export function tenantPath(id: string): string {
  return PATHS.tenant.replace(':id', id);
}
