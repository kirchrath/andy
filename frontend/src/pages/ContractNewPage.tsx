import { ChevronLeft } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';

import { contractPath, CONTRACTS_PATH } from '../navigation';
import { useStores } from '../stores';
import { ContractForm } from './ContractForm';
import { FinanceSaveNotices } from './FinanceNotices';

const ICON_SIZE = 16;

export const ContractNewPage = observer(function ContractNewPage() {
  const { t } = useTranslation();
  const { contractStore: store } = useStores();
  const navigate = useNavigate();

  // Errors of an earlier contract do not belong to this form.
  useEffect(() => {
    store.clearError();
  }, [store]);

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={CONTRACTS_PATH}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('contracts.back')}</span>
      </Link>
      <h1 className="title">{t('contracts.new')}</h1>
      <FinanceSaveNotices
        error={store.saveError}
        onReload={() => {
          store.clearError();
        }}
      />
      <ContractForm
        saving={store.saving}
        onSubmit={(content) =>
          void store.create(content).then((id) => {
            if (id !== null) {
              void navigate(contractPath(id));
            }
          })
        }
      />
    </section>
  );
});
