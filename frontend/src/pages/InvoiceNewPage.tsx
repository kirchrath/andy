import { ChevronLeft } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useSearchParams } from 'react-router';

import { invoicePath, INVOICES_PATH } from '../navigation';
import { useStores } from '../stores';
import { FinanceSaveNotices } from './FinanceNotices';
import { InvoiceForm } from './InvoiceForm';

const ICON_SIZE = 16;
export const CONTRACT_PARAMETER = 'contract';

export const InvoiceNewPage = observer(function InvoiceNewPage() {
  const { t } = useTranslation();
  const { invoiceStore: store, contractListStore } = useStores();
  const navigate = useNavigate();
  const contractId = useSearchParams()[0].get(CONTRACT_PARAMETER) ?? undefined;

  useEffect(() => {
    store.clearError();
    void contractListStore.load();
  }, [store, contractListStore]);

  return (
    <section className="page">
      <Link className="element-back has-text-grey" to={INVOICES_PATH}>
        <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
        <span>{t('invoices.back')}</span>
      </Link>
      <h1 className="title">{t('invoices.new')}</h1>
      <FinanceSaveNotices
        error={store.saveError}
        onReload={() => {
          store.clearError();
        }}
      />
      <InvoiceForm
        contractId={contractId}
        saving={store.saving}
        onSubmit={(content) =>
          void store.create(content).then((id) => {
            if (id !== null) {
              void navigate(invoicePath(id));
            }
          })
        }
      />
    </section>
  );
});
