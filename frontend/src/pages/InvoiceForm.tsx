import { observer } from 'mobx-react-lite';
import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { InvoiceContentDto, InvoiceDataDto } from '../api';
import { useStores } from '../stores';
import { MAX_FINANCE_TEXT_LENGTH } from './ContractForm';
import { FormField } from './FormField';
import { compact, toNumber, toOptional } from './financeFormat';

interface InvoiceFormProps {
  /** The stored state; without it the form is empty (new invoice). */
  invoice?: InvoiceDataDto;
  /** The contract that is preselected in a new invoice. */
  contractId?: string | undefined;
  saving: boolean;
  onSubmit: (content: InvoiceContentDto) => void;
}

function text(value: string | number | undefined): string {
  return value === undefined ? '' : String(value);
}

/** The fields of an invoice; used to create and to edit. */
export const InvoiceForm = observer(function InvoiceForm({ invoice, contractId, saving, onSubmit }: InvoiceFormProps) {
  const { t } = useTranslation();
  const { contractListStore } = useStores();
  const [sender, setSender] = useState(text(invoice?.sender));
  const [invoiceNumber, setInvoiceNumber] = useState(text(invoice?.invoiceNumber));
  const [amount, setAmount] = useState(text(invoice?.amount));
  const [currency, setCurrency] = useState(text(invoice?.currency));
  const [invoiceDate, setInvoiceDate] = useState(text(invoice?.invoiceDate));
  const [dueDate, setDueDate] = useState(text(invoice?.dueDate));
  const [contract, setContract] = useState(text(invoice?.contractId ?? contractId));
  const [senderMissing, setSenderMissing] = useState(false);

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedSender = sender.trim();
    setSenderMissing(trimmedSender === '');
    if (trimmedSender === '') {
      return;
    }
    const optional = compact<InvoiceContentDto>({
      invoiceNumber: toOptional(invoiceNumber),
      amount: toNumber(amount),
      currency: toOptional(currency)?.toUpperCase(),
      invoiceDate: toOptional(invoiceDate),
      dueDate: toOptional(dueDate),
      contractId: toOptional(contract),
    });
    onSubmit({ sender: trimmedSender, ...optional });
  };

  return (
    <form className="box element-form" aria-label={t('invoices.formLabel')} noValidate onSubmit={submit}>
      <div className="finance-fields">
        <FormField
          id="invoice-sender"
          label={t('invoices.senderLabel')}
          value={sender}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          error={senderMissing ? t('invoices.senderMissing') : undefined}
          onChange={(value) => {
            setSender(value);
            setSenderMissing(false);
          }}
        />
        <FormField
          id="invoice-number"
          label={t('invoices.numberLabel')}
          value={invoiceNumber}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          onChange={setInvoiceNumber}
        />
        <FormField
          id="invoice-amount"
          label={t('invoices.amountLabel')}
          type="number"
          step="any"
          min={0}
          value={amount}
          onChange={setAmount}
        />
        <FormField
          id="invoice-currency"
          label={t('invoices.currencyLabel')}
          maxLength={3}
          value={currency}
          onChange={setCurrency}
        />
        <FormField
          id="invoice-date"
          label={t('invoices.dateLabel')}
          type="date"
          value={invoiceDate}
          onChange={setInvoiceDate}
        />
        <FormField id="invoice-due" label={t('invoices.dueLabel')} type="date" value={dueDate} onChange={setDueDate} />
        <div className="field">
          <label className="label" htmlFor="invoice-contract">
            {t('invoices.contractLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="invoice-contract"
                value={contract}
                onChange={(event) => {
                  setContract(event.target.value);
                }}
              >
                <option value="">–</option>
                {contractListStore.items.map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.data.title}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
      </div>
      <div className="buttons is-right">
        <button type="submit" className={saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('invoices.save')}
        </button>
      </div>
    </form>
  );
});
