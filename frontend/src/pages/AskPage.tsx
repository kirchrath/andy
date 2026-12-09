import { Trash2 } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect, useState, type SyntheticEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { AskMessageDto } from '../api';
import { AI_SETTINGS_PATH, askSourcePath } from '../navigation';
import { useStores } from '../stores';

/** Questions to Andy: conversations on the left, the open one with its answers on the right. */
export const AskPage = observer(function AskPage() {
  const { t } = useTranslation();
  const { askStore: store } = useStores();

  useEffect(() => {
    void store.loadConversations();
  }, [store]);

  return (
    <section className="page">
      <h1 className="title">{t('ask.title')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('ask.lead')}</p>
      <div className="columns">
        <div className="column is-one-quarter">
          <Conversations />
        </div>
        <div className="column">
          <Conversation />
        </div>
      </div>
    </section>
  );
});

const Conversations = observer(function Conversations() {
  const { t } = useTranslation();
  const { askStore: store } = useStores();

  return (
    <nav aria-label={t('ask.conversations')}>
      <button
        type="button"
        className="button is-primary is-fullwidth mb-3"
        onClick={() => {
          store.startNew();
        }}
      >
        {t('ask.new')}
      </button>
      {store.loadState === 'failed' && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('ask.listError')}</p>
          <button type="button" className="button is-small" onClick={() => void store.loadConversations()}>
            {t('ask.retry')}
          </button>
        </div>
      )}
      {store.loadState === 'loaded' && store.conversations.length === 0 && (
        <p className="has-text-grey">{t('ask.empty')}</p>
      )}
      <ul>
        {store.conversations.map((conversation) => (
          <li key={conversation.id} className="is-flex is-align-items-center mb-1">
            <button
              type="button"
              className={
                conversation.id === store.conversationId
                  ? 'button is-small is-link is-light is-flex-grow-1 is-justify-content-flex-start'
                  : 'button is-small is-ghost is-flex-grow-1 is-justify-content-flex-start'
              }
              aria-current={conversation.id === store.conversationId ? 'true' : undefined}
              onClick={() => void store.open(conversation.id)}
            >
              {conversation.title === '' ? t('ask.untitled') : conversation.title}
            </button>
            <button
              type="button"
              className="button is-small is-ghost"
              aria-label={`${t('ask.delete')}: ${conversation.title === '' ? t('ask.untitled') : conversation.title}`}
              onClick={() => void store.remove(conversation.id)}
            >
              <Trash2 size={14} aria-hidden="true" />
            </button>
          </li>
        ))}
      </ul>
    </nav>
  );
});

const Conversation = observer(function Conversation() {
  const { t } = useTranslation();
  const { askStore: store } = useStores();
  const [text, setText] = useState('');

  const submit = (event: SyntheticEvent) => {
    event.preventDefault();
    const question = text;
    setText('');
    void store.ask(question);
  };

  return (
    <div>
      {store.messages.length === 0 && store.question === null && <p className="has-text-grey">{t('ask.start')}</p>}
      <ul aria-live="polite">
        {store.messages.map((message) => (
          <Message key={message.id} message={message} />
        ))}
        {store.question !== null && (
          <>
            <li className="box">
              <p className="is-size-7 has-text-grey">{t('ask.member')}</p>
              <p className="ask-text">{store.question}</p>
            </li>
            <li className="box">
              <p className="is-size-7 has-text-grey">{t('ask.assistant')}</p>
              <p className="ask-text">{store.answer === '' ? t('ask.thinking') : store.answer}</p>
            </li>
          </>
        )}
      </ul>
      {store.error !== null && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t(`ask.${store.error}`)}</p>
          {store.error === 'notConfigured' && <Link to={AI_SETTINGS_PATH}>{t('ask.toSettings')}</Link>}
        </div>
      )}
      <form aria-label={t('ask.questionLabel')} onSubmit={submit}>
        <div className="field has-addons">
          <div className="control is-expanded">
            <input
              className="input"
              type="text"
              aria-label={t('ask.questionLabel')}
              maxLength={2000}
              value={text}
              disabled={store.asking}
              onChange={(event) => {
                setText(event.target.value);
              }}
            />
          </div>
          <div className="control">
            <button
              type="submit"
              className={store.asking ? 'button is-primary is-loading' : 'button is-primary'}
              disabled={store.asking || text.trim() === ''}
            >
              {t('ask.send')}
            </button>
          </div>
        </div>
      </form>
    </div>
  );
});

const Message = observer(function Message({ message }: { message: AskMessageDto }) {
  const { t } = useTranslation();
  return (
    <li className="box">
      <p className="is-size-7 has-text-grey">{t(message.role === 'MEMBER' ? 'ask.member' : 'ask.assistant')}</p>
      <p className="ask-text">{message.content}</p>
      {message.sources.length > 0 && (
        <div className="tags mt-2" aria-label={t('ask.sources')}>
          {message.sources.map((source) => (
            <Link key={source.id} className="tag is-link is-light" to={askSourcePath(source.kind, source.id)}>
              {t(`ask.kind.${source.kind}`)}: {source.title}
            </Link>
          ))}
        </div>
      )}
    </li>
  );
});
