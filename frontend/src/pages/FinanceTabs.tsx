import { useTranslation } from 'react-i18next';
import { NavLink } from 'react-router';

import { CONTRACTS_PATH, INVOICES_PATH } from '../navigation';

/** The two tabs of the finance area. */
export function FinanceTabs() {
  const { t } = useTranslation();
  return (
    <>
      <h1 className="title">{t('navigation.finance')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('finance.lead')}</p>
      <nav className="tabs finance-tabs" aria-label={t('finance.tabsLabel')}>
        <ul>
          <li>
            <NavLink to={CONTRACTS_PATH}>{t('finance.contracts')}</NavLink>
          </li>
          <li>
            <NavLink to={INVOICES_PATH}>{t('finance.invoices')}</NavLink>
          </li>
        </ul>
      </nav>
    </>
  );
}
