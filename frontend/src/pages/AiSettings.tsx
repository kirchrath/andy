import { observer } from 'mobx-react-lite';
import { useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { AiProviderTypeDto, AiSettingListItemDto } from '../api';
import { useStores } from '../stores';

const TYPES: readonly AiProviderTypeDto[] = ['OLLAMA', 'ANTHROPIC', 'OPENAI'];
const DEFAULT_TYPE: AiProviderTypeDto = 'OLLAMA';

/** The provider of one life area: type, address, model and API key, with a connection test. */
export const AiSettingForm = observer(function AiSettingForm({ item }: { item: AiSettingListItemDto }) {
  const { t } = useTranslation();
  const { settingsStore: store } = useStores();
  const [type, setType] = useState<AiProviderTypeDto>(item.data?.type ?? DEFAULT_TYPE);
  const [baseUrl, setBaseUrl] = useState(item.data?.baseUrl ?? '');
  const [model, setModel] = useState(item.data?.model ?? '');
  const [apiKey, setApiKey] = useState('');
  const [modelMissing, setModelMissing] = useState(false);
  const id = `ai-${item.area}`;
  const result = store.testResults[`ai.${item.area}`];

  const save = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedModel = model.trim();
    setModelMissing(trimmedModel === '');
    if (trimmedModel === '') {
      return;
    }
    const saved = await store.saveAi(
      item.area,
      { type, ...(baseUrl.trim() === '' ? {} : { baseUrl: baseUrl.trim() }), model: trimmedModel },
      apiKey,
    );
    if (saved) {
      setApiKey('');
    }
  };

  return (
    <form
      className="box element-form"
      aria-label={t('settings.ai.formLabel', { area: t(`lifeArea.${item.area}`) })}
      noValidate
      onSubmit={(event) => void save(event)}
    >
      <h3 className="title is-5">{t(`lifeArea.${item.area}`)}</h3>
      {item.data === undefined && <p className="help is-warning">{t('settings.ai.missing')}</p>}
      <div className="field">
        <label className="label" htmlFor={`${id}-type`}>
          {t('settings.ai.type')}
        </label>
        <div className="select">
          <select
            id={`${id}-type`}
            value={type}
            onChange={(event) => {
              setType(event.target.value as AiProviderTypeDto);
            }}
          >
            {TYPES.map((option) => (
              <option key={option} value={option}>
                {t(`settings.ai.types.${option}`)}
              </option>
            ))}
          </select>
        </div>
      </div>
      <div className="field">
        <label className="label" htmlFor={`${id}-url`}>
          {t('settings.ai.baseUrl')}
        </label>
        <input
          id={`${id}-url`}
          className="input"
          value={baseUrl}
          placeholder={t('settings.ai.baseUrlHelp')}
          onChange={(event) => {
            setBaseUrl(event.target.value);
          }}
        />
      </div>
      <div className="field">
        <label className="label" htmlFor={`${id}-model`}>
          {t('settings.ai.model')}
        </label>
        <input
          id={`${id}-model`}
          className={modelMissing ? 'input is-danger' : 'input'}
          value={model}
          aria-invalid={modelMissing}
          onChange={(event) => {
            setModel(event.target.value);
            setModelMissing(false);
          }}
        />
        {modelMissing && <p className="help is-danger">{t('settings.ai.modelMissing')}</p>}
      </div>
      {type !== 'OLLAMA' && (
        <div className="field">
          <label className="label" htmlFor={`${id}-key`}>
            {t('settings.ai.apiKey')}
          </label>
          <input
            id={`${id}-key`}
            className="input"
            type="password"
            autoComplete="off"
            value={apiKey}
            placeholder={item.apiKeySet ? t('settings.ai.apiKeySet') : ''}
            onChange={(event) => {
              setApiKey(event.target.value);
            }}
          />
          <p className="help">{t('settings.ai.apiKeyHelp')}</p>
        </div>
      )}
      <div className="buttons">
        <button type="submit" className="button is-primary">
          {t('settings.save')}
        </button>
        <button
          type="button"
          className="button"
          disabled={item.data === undefined}
          onClick={() => void store.testAi(item.area)}
        >
          {t('settings.test')}
        </button>
      </div>
      {result !== undefined && (
        <p className={result.ok ? 'help is-success' : 'help is-danger'} role="status">
          {result.ok ? t('settings.testOk') : t('settings.testFailed', { reason: result.message })}
        </p>
      )}
    </form>
  );
});
