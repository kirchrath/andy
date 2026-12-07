import { Navigate, type RouteObject } from 'react-router';

import { AppLayout } from './layout';
import { TenantCreatePage, TenantDetailPage, TenantListPage } from './pages';
import { PATHS } from './paths';

export const routes: RouteObject[] = [
  {
    element: <AppLayout />,
    children: [
      { path: PATHS.tenants, element: <TenantListPage /> },
      { path: PATHS.newTenant, element: <TenantCreatePage /> },
      { path: PATHS.tenant, element: <TenantDetailPage /> },
      { path: '*', element: <Navigate to={PATHS.tenants} replace /> },
    ],
  },
];
