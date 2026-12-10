import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { ContractContentDto, ContractDataDto } from '../api';
import { FormField } from './FormField';
import { compact, toNumber, toOptional } from './financeFormat';

export const MAX_FINANCE_TEXT_LENGTH = 200;
const NOTICE_UNITS = ['DAYS', 'WEEKS', 'MONTHS'] as const;
const INTERVALS = ['ONCE', 'MONTHLY', 'QUARTERLY', 'YEARLY'] as const;
const EMPTY = '';

interface ContractFormProps {
  /** The stored state; without it the form is empty (new contract). */
  contract?: ContractDataDto;
  saving: boolean;
  onSubmit: (content: ContractContentDto) => void;
}

function text(value: string | number | undefined): string {
  return value === undefined ? EMPTY : String(value);
}

/** The fields of a contract; used to create and to edit. */
export function ContractForm({ contract, saving, onSubmit }: ContractFormProps) {
  const { t } = useTranslation();
  const [title, setTitle] = useState(text(contract?.title));
  const [provider, setProvider] = useState(text(contract?.provider));
  const [contractNumber, setContractNumber] = useState(text(contract?.contractNumber));
  const [startDate, setStartDate] = useState(text(contract?.startDate));
  const [durationMonths, setDurationMonths] = useState(text(contract?.durationMonths));
  const [noticeAmount, setNoticeAmount] = useState(text(contract?.noticeAmount));
  const [noticeUnit, setNoticeUnit] = useState(text(contract?.noticeUnit));
  const [costAmount, setCostAmount] = useState(text(contract?.costAmount));
  const [costCurrency, setCostCurrency] = useState(text(contract?.costCurrency));
  const [costInterval, setCostInterval] = useState(text(contract?.costInterval));
  const [cancellationDate, setCancellationDate] = useState(
    contract?.cancellationDateSetByMember === true ? text(contract.nextCancellationDate) : EMPTY,
  );
  const [leadWeeks, setLeadWeeks] = useState(text(contract?.leadWeeks));
  const [titleMissing, setTitleMissing] = useState(false);

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedTitle = title.trim();
    setTitleMissing(trimmedTitle === EMPTY);
    if (trimmedTitle === EMPTY) {
      return;
    }
    const content: ContractContentDto = { title: trimmedTitle };
    const optional = compact<ContractContentDto>({
      provider: toOptional(provider),
      contractNumber: toOptional(contractNumber),
      startDate: toOptional(startDate),
      durationMonths: toNumber(durationMonths),
      noticeAmount: toNumber(noticeAmount),
      noticeUnit: toOptional(noticeUnit) as ContractContentDto['noticeUnit'],
      costAmount: toNumber(costAmount),
      costCurrency: toOptional(costCurrency)?.toUpperCase(),
      costInterval: toOptional(costInterval) as ContractContentDto['costInterval'],
      cancellationDate: toOptional(cancellationDate),
      leadWeeks: toNumber(leadWeeks),
    });
    onSubmit({ ...content, ...optional });
  };

  return (
    <form className="box element-form" aria-label={t('contracts.formLabel')} noValidate onSubmit={submit}>
      <div className="finance-fields">
        <FormField
          id="contract-title"
          label={t('contracts.titleLabel')}
          value={title}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          error={titleMissing ? t('contracts.titleMissing') : undefined}
          onChange={(value) => {
            setTitle(value);
            setTitleMissing(false);
          }}
        />
        <FormField
          id="contract-provider"
          label={t('contracts.providerLabel')}
          value={provider}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          onChange={setProvider}
        />
        <FormField
          id="contract-number"
          label={t('contracts.numberLabel')}
          value={contractNumber}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          onChange={setContractNumber}
        />
        <FormField
          id="contract-start"
          label={t('contracts.startLabel')}
          type="date"
          value={startDate}
          onChange={setStartDate}
        />
        <FormField
          id="contract-duration"
          label={t('contracts.durationLabel')}
          type="number"
          min={1}
          value={durationMonths}
          onChange={setDurationMonths}
        />
        <FormField
          id="contract-notice"
          label={t('contracts.noticeLabel')}
          type="number"
          min={0}
          value={noticeAmount}
          onChange={setNoticeAmount}
        />
        <div className="field">
          <label className="label" htmlFor="contract-notice-unit">
            {t('contracts.noticeUnitLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="contract-notice-unit"
                value={noticeUnit}
                onChange={(event) => {
                  setNoticeUnit(event.target.value);
                }}
              >
                <option value={EMPTY}>–</option>
                {NOTICE_UNITS.map((unit) => (
                  <option key={unit} value={unit}>
                    {t(`contracts.noticeUnit.${unit}`)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
        <FormField
          id="contract-cost"
          label={t('contracts.costLabel')}
          type="number"
          step="any"
          min={0}
          value={costAmount}
          onChange={setCostAmount}
        />
        <FormField
          id="contract-currency"
          label={t('contracts.currencyLabel')}
          maxLength={3}
          value={costCurrency}
          onChange={setCostCurrency}
        />
        <div className="field">
          <label className="label" htmlFor="contract-interval">
            {t('contracts.intervalLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="contract-interval"
                value={costInterval}
                onChange={(event) => {
                  setCostInterval(event.target.value);
                }}
              >
                <option value={EMPTY}>–</option>
                {INTERVALS.map((interval) => (
                  <option key={interval} value={interval}>
                    {t(`contracts.interval.${interval}`)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
        <FormField
          id="contract-cancellation"
          label={t('contracts.cancellationLabel')}
          type="date"
          value={cancellationDate}
          onChange={setCancellationDate}
        />
        <FormField
          id="contract-lead"
          label={t('contracts.leadLabel')}
          type="number"
          min={0}
          value={leadWeeks}
          onChange={setLeadWeeks}
        />
      </div>
      <p className="help">{t('contracts.cancellationHelp')}</p>
      <div className="buttons is-right">
        <button type="submit" className={saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('contracts.save')}
        </button>
      </div>
    </form>
  );
}
