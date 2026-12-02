import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { NavLink } from 'react-router';

import { PATHS } from '../navigation';
import { InvoiceList } from './InvoiceList';

/** "Finanzen & Verträge": the tabs for invoices and contracts. */
export const FinancePage = observer(function FinancePage() {
  const { t } = useTranslation();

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
        </ul>
      </div>
      <InvoiceList />
    </section>
  );
});
