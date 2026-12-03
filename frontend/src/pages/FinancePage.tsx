import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { NavLink, useLocation } from 'react-router';

import { CONTRACTS_PATH, PATHS } from '../navigation';
import { ContractList } from './ContractList';
import { InvoiceList } from './InvoiceList';

/** "Finanzen & Verträge": the tabs for invoices and contracts. */
export const FinancePage = observer(function FinancePage() {
  const { t } = useTranslation();
  const contracts = useLocation().pathname === CONTRACTS_PATH;

  return (
    <section className="page is-wide">
      <h1 className="title">{t('navigation.finance')}</h1>
      <div className="tabs" role="navigation" aria-label={t('finance.tabs')}>
        <ul>
          <li>
            <NavLink to={PATHS.finance} end>
              {t('finance.invoices')}
            </NavLink>
          </li>
          <li>
            <NavLink to={CONTRACTS_PATH} end>
              {t('finance.contracts')}
            </NavLink>
          </li>
        </ul>
      </div>
      {contracts ? <ContractList /> : <InvoiceList />}
    </section>
  );
});
