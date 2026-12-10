import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';

import { openTenant } from '../tenants';
import { useStores } from '../stores';
import { SelectField } from '../ui';

/** Switches to another tenant of the user; with only one tenant there is nothing to switch. */
export const TenantSwitch = observer(function TenantSwitch() {
  const { t } = useTranslation();
  const { tenantStore, tenantId } = useStores();
  if (tenantStore.tenants.length < 2) {
    return null;
  }
  return (
    <SelectField
      className="tenant-switch"
      label={t('tenant.switchLabel')}
      options={tenantStore.tenants.map((tenant) => ({ value: tenant.id, label: tenant.name }))}
      value={tenantId}
      onChange={openTenant}
    />
  );
});
