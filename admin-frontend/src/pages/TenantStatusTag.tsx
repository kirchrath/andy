import { useTranslation } from 'react-i18next';

import type { TenantStatusDto } from '../api';

const COLORS: Record<TenantStatusDto, string> = {
  PROVISIONING: 'is-info',
  ACTIVE: 'is-success',
  FAILED: 'is-danger',
  LOCKED: 'is-warning',
  DELETION_REQUESTED: 'is-warning',
  DELETING: 'is-dark',
  DELETED: 'is-light',
};

export function TenantStatusTag({ status }: { status: TenantStatusDto }) {
  const { t } = useTranslation();
  return <span className={`tag ${COLORS[status]}`}>{t(`tenantStatus.${status}`)}</span>;
}
