import { Plus, Send, Square } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { isLocalMode } from '../auth';
import { PATHS } from '../navigation';
import { LIFE_AREAS, useStores } from '../stores';
import { AskAnswer } from './AskAnswer';

const ICON_SIZE = 16;

export const AskPage = observer(function AskPage() {
  const { t } = useTranslation();
  const { askStore: store } = useStores();
  const [question, setQuestion] = useState('');

  useEffect(() => {
    void store.open();
    return () => {
      store.close();
    };
  }, [store]);

  function submit(): void {
    const text = question;
    setQuestion('');
    void store.ask(text);
  }

  return (
    <section className="page is-wide ask-page">
      <div className="element-heading">
        <h1 className="title">{t('ask.title')}</h1>
        <button
          type="button"
          className="button"
          disabled={store.messages.length === 0}
          onClick={() => {
            store.reset();
          }}
        >
          <Plus size={ICON_SIZE} aria-hidden="true" />
          <span>{t('ask.newConversation')}</span>
        </button>
      </div>
      <p className="subtitle is-6 has-text-grey">{t('ask.lead')}</p>
      {store.needsArea && (
        <div className="notification is-light">
          <p>{t('ask.chooseArea')}</p>
          <div className="buttons" role="group" aria-label={t('ask.areaLabel')}>
            {LIFE_AREAS.map((area) => (
              <button
                key={area}
                type="button"
                className="button is-small"
                onClick={() => {
                  store.chooseArea(area);
                  void store.loadStatus();
                }}
              >
                {t(`lifeArea.${area}`)}
              </button>
            ))}
          </div>
        </div>
      )}
      {store.status === 'notConfigured' && (
        <div className="notification is-warning is-light" role="alert">
          <p>{t('ask.notConfigured')}</p>
          {isLocalMode() && <Link to={PATHS.settings}>{t('ask.toSettings')}</Link>}
        </div>
      )}
      {store.status === 'failed' && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('ask.statusFailed')}</p>
          <button type="button" className="button is-small" onClick={() => void store.loadStatus()}>
            {t('ask.retry')}
          </button>
        </div>
      )}
      <ol className="ask-messages" aria-label={t('ask.conversation')}>
        {store.messages.map((message) => (
          <li key={message.id} className={message.role === 'USER' ? 'ask-message is-user' : 'ask-message'}>
            {message.role === 'USER' ? <p className="ask-question">{message.text}</p> : <AskAnswer message={message} />}
          </li>
        ))}
      </ol>
      <form
        className="ask-form"
        onSubmit={(event) => {
          event.preventDefault();
          submit();
        }}
      >
        <div className="field">
          <label className="label" htmlFor="ask-question">
            {t('ask.questionLabel')}
          </label>
          <div className="control">
            <textarea
              id="ask-question"
              className="textarea"
              rows={2}
              placeholder={t('ask.placeholder')}
              value={question}
              disabled={store.needsArea}
              onChange={(event) => {
                setQuestion(event.target.value);
              }}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
                  event.preventDefault();
                  submit();
                }
              }}
            />
          </div>
          <p className="help">{t('ask.shortcut')}</p>
        </div>
        <div className="buttons">
          <button type="submit" className="button is-primary" disabled={!store.canAsk || question.trim() === ''}>
            <Send size={ICON_SIZE} aria-hidden="true" />
            <span>{t('ask.send')}</span>
          </button>
          {store.busy && (
            <button
              type="button"
              className="button"
              onClick={() => {
                store.cancel();
              }}
            >
              <Square size={ICON_SIZE} aria-hidden="true" />
              <span>{t('ask.stop')}</span>
            </button>
          )}
        </div>
      </form>
    </section>
  );
});
