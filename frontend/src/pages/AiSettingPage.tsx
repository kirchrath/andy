import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';

import type { AiProviderTypeDto, AiSettingDto, AiSettingUpdateDto } from '../api';
import { useStores } from '../stores';
import { FormField } from './FormField';
import { toOptional } from './financeFormat';
import { SettingsLoadMessage, SettingsTabs } from './SettingsTabs';

const PROVIDERS: readonly AiProviderTypeDto[] = ['OLLAMA', 'ANTHROPIC', 'OPENAI'];
const MAX_LENGTH = 500;
const MAX_TOOL_CALLS = 20;
const MAX_RESULTS = 100;

/** An empty value keeps the stored limit (`undefined`); a value outside `1…max` is invalid (`null`). */
function parseLimit(value: string, max: number): number | null | undefined {
  const text = value.trim();
  if (text === '') {
    return undefined;
  }
  const number = Number(text);
  return Number.isInteger(number) && number >= 1 && number <= max ? number : null;
}

export const AiSettingPage = observer(function AiSettingPage() {
  const { aiSettingStore: store } = useStores();

  useEffect(() => {
    void store.load();
  }, [store]);

  return (
    <section className="page">
      <SettingsTabs />
      {store.loadState === 'loaded' ? (
        // A new version resets the form to the stored state; the key is never part of it.
        <AiSettingForm key={store.setting?.audit.version ?? 0} setting={store.setting} />
      ) : (
        <SettingsLoadMessage state={store.loadState} onRetry={() => void store.load()} />
      )}
    </section>
  );
});

const AiSettingForm = observer(function AiSettingForm({ setting }: { setting: AiSettingDto | null }) {
  const { t } = useTranslation();
  const { aiSettingStore: store } = useStores();
  const [type, setType] = useState<AiProviderTypeDto>(setting?.type ?? 'ANTHROPIC');
  const [baseUrl, setBaseUrl] = useState(setting?.baseUrl ?? '');
  const [model, setModel] = useState(setting?.model ?? '');
  const [apiKey, setApiKey] = useState('');
  const [modelMissing, setModelMissing] = useState(false);
  const [toolCalls, setToolCalls] = useState(String(setting?.askMaxToolCalls ?? ''));
  const [results, setResults] = useState(String(setting?.askMaxResults ?? ''));
  const [limitsInvalid, setLimitsInvalid] = useState(false);

  const submit = async (event: SyntheticEvent) => {
    event.preventDefault();
    const trimmedModel = model.trim();
    const parsedToolCalls = parseLimit(toolCalls, MAX_TOOL_CALLS);
    const parsedResults = parseLimit(results, MAX_RESULTS);
    setModelMissing(trimmedModel === '');
    setLimitsInvalid(parsedToolCalls === null || parsedResults === null);
    if (trimmedModel === '' || parsedToolCalls === null || parsedResults === null) {
      return;
    }
    const update: AiSettingUpdateDto = { type, model: trimmedModel };
    const url = toOptional(baseUrl);
    if (url !== undefined) {
      update.baseUrl = url;
    }
    if (apiKey !== '') {
      update.apiKey = apiKey;
    }
    if (parsedToolCalls !== undefined) {
      update.askMaxToolCalls = parsedToolCalls;
    }
    if (parsedResults !== undefined) {
      update.askMaxResults = parsedResults;
    }
    await store.save(update);
  };

  return (
    <form
      className="box element-form"
      aria-label={t('aiSetting.formLabel')}
      noValidate
      onSubmit={(e) => void submit(e)}
    >
      <p className="has-text-grey">{t('aiSetting.intro')}</p>
      <div className="field">
        <label className="label" htmlFor="ai-type">
          {t('aiSetting.typeLabel')}
        </label>
        <div className="control">
          <div className="select">
            <select
              id="ai-type"
              value={type}
              onChange={(event) => {
                setType(event.target.value as AiProviderTypeDto);
              }}
            >
              {PROVIDERS.map((provider) => (
                <option key={provider} value={provider}>
                  {t(`aiSetting.type.${provider}`)}
                </option>
              ))}
            </select>
          </div>
        </div>
      </div>
      {type === 'OLLAMA' && setting?.ollamaAllowed === false && (
        <p className="notification is-warning is-light" role="note">
          {t('aiSetting.ollamaNotAllowed')}
        </p>
      )}
      <FormField
        id="ai-url"
        label={t('aiSetting.baseUrlLabel')}
        value={baseUrl}
        maxLength={MAX_LENGTH}
        onChange={setBaseUrl}
      />
      <p className="help">{t('aiSetting.baseUrlHelp')}</p>
      <FormField
        id="ai-model"
        label={t('aiSetting.modelLabel')}
        value={model}
        maxLength={MAX_LENGTH}
        error={modelMissing ? t('aiSetting.modelMissing') : undefined}
        onChange={(value) => {
          setModel(value);
          setModelMissing(false);
        }}
      />
      <FormField
        id="ai-key"
        label={t('aiSetting.apiKeyLabel')}
        type="password"
        value={apiKey}
        maxLength={MAX_LENGTH}
        onChange={setApiKey}
      />
      <p className="help">{t(setting?.apiKeySet === true ? 'aiSetting.apiKeySet' : 'aiSetting.apiKeyNotSet')}</p>
      <p className="has-text-grey">{t('aiSetting.askIntro')}</p>
      <FormField
        id="ai-tool-calls"
        label={t('aiSetting.askToolCallsLabel')}
        type="number"
        min={1}
        value={toolCalls}
        error={limitsInvalid ? t('aiSetting.askLimitsInvalid') : undefined}
        onChange={(value) => {
          setToolCalls(value);
          setLimitsInvalid(false);
        }}
      />
      <FormField
        id="ai-results"
        label={t('aiSetting.askResultsLabel')}
        type="number"
        min={1}
        value={results}
        onChange={(value) => {
          setResults(value);
          setLimitsInvalid(false);
        }}
      />
      {store.saveError !== null && (
        <p className="notification is-danger is-light" role="alert">
          {t(`aiSetting.${store.saveError}`)}
        </p>
      )}
      {store.testResult !== null && (
        <p
          className={store.testResult.ok ? 'notification is-success is-light' : 'notification is-danger is-light'}
          role="status"
        >
          {t(store.testResult.ok ? 'aiSetting.testOk' : 'aiSetting.testFailed', { message: store.testResult.message })}
        </p>
      )}
      <div className="buttons is-right">
        <button
          type="button"
          className={store.testing ? 'button is-loading' : 'button'}
          disabled={setting === null}
          onClick={() => void store.test()}
        >
          {t('aiSetting.test')}
        </button>
        <button type="submit" className={store.saving ? 'button is-primary is-loading' : 'button is-primary'}>
          {t('aiSetting.save')}
        </button>
      </div>
    </form>
  );
});
