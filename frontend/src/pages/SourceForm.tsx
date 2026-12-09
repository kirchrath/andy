import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { SourceCreateDto, SourceDto, SourceTypeDto, SourceUpdateDto } from '../api';
import { MAX_FINANCE_TEXT_LENGTH } from './ContractForm';
import { compact, toNumber, toOptional, todayIso } from './financeFormat';
import { FormField } from './FormField';
import { SOURCE_TYPES, sourceFields } from './sourceFields';

type SourceFormProps = { saving: boolean } & (
  | { source?: undefined; onCreate: (source: SourceCreateDto) => void }
  | { source: SourceDto; onUpdate: (source: SourceUpdateDto) => void }
);

function text(value: string | number | undefined): string {
  return value === undefined ? '' : String(value);
}

/** The fields of a source; which ones depend on its type, and the type and the first day cannot be changed later. */
function lines(values: string[] | undefined): string {
  return (values ?? []).join('\n');
}

function toLines(value: string): string[] {
  return value
    .split('\n')
    .map((line) => line.trim())
    .filter((line) => line !== '');
}

interface ExclusionFieldProps {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
}

/** One exclusion text per line. */
function ExclusionField({ id, label, value, onChange }: ExclusionFieldProps) {
  return (
    <div className="field">
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <div className="control">
        <textarea
          id={id}
          className="textarea"
          rows={3}
          value={value}
          onChange={(event) => {
            onChange(event.target.value);
          }}
        />
      </div>
    </div>
  );
}

export function SourceForm(props: SourceFormProps) {
  const { source, saving } = props;
  const { t } = useTranslation();
  const [type, setType] = useState<SourceTypeDto>(source?.type ?? 'MAIL_IMAP');
  const [name, setName] = useState(text(source?.name));
  const [host, setHost] = useState(text(source?.host));
  const [port, setPort] = useState(text(source?.port));
  const [mailbox, setMailbox] = useState(text(source?.mailbox));
  const [url, setUrl] = useState(text(source?.url));
  const [username, setUsername] = useState(text(source?.username));
  const [password, setPassword] = useState('');
  const [excludedSenders, setExcludedSenders] = useState(lines(source?.excludedSenders));
  const [excludedSubjects, setExcludedSubjects] = useState(lines(source?.excludedSubjects));
  const [excludedTexts, setExcludedTexts] = useState(lines(source?.excludedTexts));
  const [since, setSince] = useState(source?.since ?? todayIso());
  const [missing, setMissing] = useState({ name: false, username: false, since: false });
  const fields = sourceFields(type);

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    const trimmedUsername = username.trim();
    const next = {
      name: trimmedName === '',
      username: trimmedUsername === '',
      since: source === undefined && since === '',
    };
    setMissing(next);
    if (next.name || next.username || next.since) {
      return;
    }
    const optional = compact<SourceUpdateDto>({
      host: fields.imap ? toOptional(host) : undefined,
      port: fields.imap ? toNumber(port) : undefined,
      mailbox: fields.imap ? toOptional(mailbox) : undefined,
      url: fields.url ? toOptional(url) : undefined,
      password: fields.password ? toOptional(password) : undefined,
      excludedSenders: fields.mail ? toLines(excludedSenders) : undefined,
      excludedSubjects: fields.mail ? toLines(excludedSubjects) : undefined,
      excludedTexts: fields.mail ? toLines(excludedTexts) : undefined,
    });
    if (props.source === undefined) {
      props.onCreate({ type, name: trimmedName, username: trimmedUsername, since, ...optional });
    } else {
      props.onUpdate({
        name: trimmedName,
        username: trimmedUsername,
        version: props.source.audit.version,
        ...optional,
      });
    }
  };

  return (
    <form className="box element-form" aria-label={t('sources.formLabel')} noValidate onSubmit={submit}>
      <div className="finance-fields">
        <div className="field">
          <label className="label" htmlFor="source-type">
            {t('sources.typeLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="source-type"
                value={type}
                disabled={source !== undefined}
                onChange={(event) => {
                  setType(event.target.value as SourceTypeDto);
                }}
              >
                {SOURCE_TYPES.map((value) => (
                  <option key={value} value={value}>
                    {t(`sources.type.${value}`)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
        <FormField
          id="source-name"
          label={t('sources.nameLabel')}
          value={name}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          error={missing.name ? t('sources.nameMissing') : undefined}
          onChange={(value) => {
            setName(value);
            setMissing((current) => ({ ...current, name: false }));
          }}
        />
        {fields.imap && (
          <>
            <FormField id="source-host" label={t('sources.hostLabel')} value={host} onChange={setHost} />
            <FormField
              id="source-port"
              label={t('sources.portLabel')}
              type="number"
              min={1}
              value={port}
              onChange={setPort}
            />
            <FormField id="source-mailbox" label={t('sources.mailboxLabel')} value={mailbox} onChange={setMailbox} />
          </>
        )}
        {fields.url && <FormField id="source-url" label={t('sources.urlLabel')} value={url} onChange={setUrl} />}
        <FormField
          id="source-username"
          label={t(fields.consent ? 'sources.accountLabel' : 'sources.usernameLabel')}
          value={username}
          error={missing.username ? t('sources.usernameMissing') : undefined}
          onChange={(value) => {
            setUsername(value);
            setMissing((current) => ({ ...current, username: false }));
          }}
        />
        {fields.password && (
          <FormField
            id="source-password"
            label={t('sources.passwordLabel')}
            type="password"
            value={password}
            onChange={setPassword}
          />
        )}
        {fields.mail && (
          <>
            <ExclusionField
              id="source-excluded-senders"
              label={t('sources.excludedSendersLabel')}
              value={excludedSenders}
              onChange={setExcludedSenders}
            />
            <ExclusionField
              id="source-excluded-subjects"
              label={t('sources.excludedSubjectsLabel')}
              value={excludedSubjects}
              onChange={setExcludedSubjects}
            />
            <ExclusionField
              id="source-excluded-texts"
              label={t('sources.excludedTextsLabel')}
              value={excludedTexts}
              onChange={setExcludedTexts}
            />
            {source !== undefined && (
              <p className="help">{t('sources.skippedMails', { count: source.skippedMails })}</p>
            )}
          </>
        )}
        <FormField
          id="source-since"
          label={t('sources.sinceLabel')}
          type="date"
          value={since}
          disabled={source !== undefined}
          error={missing.since ? t('sources.sinceMissing') : undefined}
          onChange={(value) => {
            setSince(value);
            setMissing((current) => ({ ...current, since: false }));
          }}
        />
      </div>
      {fields.password && source?.passwordSet === true && <p className="help">{t('sources.passwordKept')}</p>}
      {fields.consent && <p className="help">{t('sources.consentHelp')}</p>}
      <div className="buttons is-right">
        <button type="submit" className={saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('sources.save')}
        </button>
      </div>
    </form>
  );
}
