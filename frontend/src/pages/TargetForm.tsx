import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { TargetCreateDto, TargetDto, TargetKindDto, TargetTypeDto, TargetUpdateDto } from '../api';
import { MAX_FINANCE_TEXT_LENGTH } from './ContractForm';
import { compact, toOptional } from './financeFormat';
import { FormField } from './FormField';
import { isConsentTarget, TARGET_TYPES, targetKinds } from './targetFields';

type TargetFormProps = { saving: boolean } & (
  | { target?: undefined; onCreate: (target: TargetCreateDto) => void }
  | { target: TargetDto; onUpdate: (target: TargetUpdateDto) => void }
);

function text(value: string | undefined): string {
  return value ?? '';
}

/** The fields of a target; type and kind cannot be changed later, and a target at Google has no credentials. */
export function TargetForm(props: TargetFormProps) {
  const { target, saving } = props;
  const { t } = useTranslation();
  const [type, setType] = useState<TargetTypeDto>(target?.type ?? 'CALDAV');
  const [kind, setKind] = useState<TargetKindDto>(target?.kind ?? 'APPOINTMENT');
  const [name, setName] = useState(text(target?.name));
  const [url, setUrl] = useState(text(target?.url));
  const [username, setUsername] = useState(text(target?.username));
  const [password, setPassword] = useState('');
  const [paused, setPaused] = useState(target?.paused ?? false);
  const [nameMissing, setNameMissing] = useState(false);
  const consent = isConsentTarget(type);

  const changeType = (next: TargetTypeDto) => {
    setType(next);
    setKind(targetKinds(next)[0]);
  };

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedName = name.trim();
    setNameMissing(trimmedName === '');
    if (trimmedName === '') {
      return;
    }
    const credentials = compact<TargetUpdateDto>({
      url: consent ? undefined : toOptional(url),
      username: consent ? undefined : toOptional(username),
      password: consent ? undefined : toOptional(password),
    });
    if (props.target === undefined) {
      props.onCreate({ type, kind, name: trimmedName, ...credentials });
    } else {
      props.onUpdate({ name: trimmedName, paused, version: props.target.audit.version, ...credentials });
    }
  };

  return (
    <form className="box element-form" aria-label={t('targets.formLabel')} noValidate onSubmit={submit}>
      <div className="finance-fields">
        <div className="field">
          <label className="label" htmlFor="target-type">
            {t('targets.typeLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="target-type"
                value={type}
                disabled={target !== undefined}
                onChange={(event) => {
                  changeType(event.target.value as TargetTypeDto);
                }}
              >
                {TARGET_TYPES.map((value) => (
                  <option key={value} value={value}>
                    {t(`targets.type.${value}`)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
        <div className="field">
          <label className="label" htmlFor="target-kind">
            {t('targets.kindLabel')}
          </label>
          <div className="control">
            <div className="select is-fullwidth">
              <select
                id="target-kind"
                value={kind}
                disabled={target !== undefined}
                onChange={(event) => {
                  setKind(event.target.value as TargetKindDto);
                }}
              >
                {targetKinds(type).map((value) => (
                  <option key={value} value={value}>
                    {t(`targets.kind.${value}`)}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>
        <FormField
          id="target-name"
          label={t('sources.nameLabel')}
          value={name}
          maxLength={MAX_FINANCE_TEXT_LENGTH}
          error={nameMissing ? t('sources.nameMissing') : undefined}
          onChange={(value) => {
            setName(value);
            setNameMissing(false);
          }}
        />
        {!consent && (
          <>
            <FormField id="target-url" label={t('targets.urlLabel')} value={url} onChange={setUrl} />
            <FormField
              id="target-username"
              label={t('sources.usernameLabel')}
              value={username}
              onChange={setUsername}
            />
            <FormField
              id="target-password"
              label={t('sources.passwordLabel')}
              type="password"
              value={password}
              onChange={setPassword}
            />
          </>
        )}
      </div>
      {!consent && target?.passwordSet === true && <p className="help">{t('sources.passwordKept')}</p>}
      {consent && <p className="help">{t('sources.consentHelp')}</p>}
      {target !== undefined && (
        <div className="field">
          <label className="checkbox">
            <input
              type="checkbox"
              checked={paused}
              onChange={(event) => {
                setPaused(event.target.checked);
              }}
            />{' '}
            {t('targets.pausedLabel')}
          </label>
        </div>
      )}
      <div className="buttons is-right">
        <button type="submit" className={saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('sources.save')}
        </button>
      </div>
    </form>
  );
}
