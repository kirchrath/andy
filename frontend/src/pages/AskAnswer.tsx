import { Check, Copy } from 'lucide-react';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { AskStepEventDto } from '../api';
import type { ChatMessage } from '../stores';
import { AskProposalCard } from './AskProposalCard';
import { ELEMENT_PATHS, plainText, withSources } from './askText';

const ICON_SIZE = 16;
const COPIED_MILLISECONDS = 2000;

/** The answer of Andy to a question: text with source links, the sources, how it was searched, proposals and copying. */
export function AskAnswer({ message }: { message: ChatMessage }) {
  const { t } = useTranslation();
  const [copied, setCopied] = useState(false);

  function copy(): void {
    void navigator.clipboard.writeText(plainText(message.text)).then(() => {
      setCopied(true);
      setTimeout(() => {
        setCopied(false);
      }, COPIED_MILLISECONDS);
    });
  }

  return (
    <div className="ask-answer">
      {message.state === 'streaming' && message.text === '' && (
        <p className="has-text-grey" role="status">
          {t('ask.thinking')}
        </p>
      )}
      {message.text !== '' && <p className="ask-text">{withSources(message.text, message.sources)}</p>}
      {message.state === 'cancelled' && <p className="help">{t('ask.cancelled')}</p>}
      {message.state === 'error' && (
        <p className="notification is-danger is-light" role="alert">
          {t(`ask.error.${String(message.errorCode)}`, { defaultValue: t('ask.error.FAILED') })}
        </p>
      )}
      {message.limited && <p className="help">{t('ask.limited')}</p>}
      {message.sources.length > 0 && (
        <ol className="ask-sources" aria-label={t('ask.sources')}>
          {message.sources.map((source) => (
            <li key={source.id}>
              <Link to={ELEMENT_PATHS[source.kind](source.id)}>{source.title}</Link>
              <span className="has-text-grey"> · {t(`ask.kind.${source.kind}`)}</span>
            </li>
          ))}
        </ol>
      )}
      {message.steps.length > 0 && (
        <details className="ask-steps">
          <summary>{t('ask.steps', { count: message.steps.length })}</summary>
          <ul>
            {message.steps.map((step, index) => (
              <li key={index}>
                <StepView step={step} />
              </li>
            ))}
          </ul>
        </details>
      )}
      {message.proposals.map((card) => (
        <AskProposalCard key={card.id} card={card} />
      ))}
      {message.state === 'done' && message.text !== '' && (
        <button type="button" className="button is-small is-white" onClick={copy}>
          {copied ? <Check size={ICON_SIZE} aria-hidden="true" /> : <Copy size={ICON_SIZE} aria-hidden="true" />}
          <span>{copied ? t('ask.copied') : t('ask.copy')}</span>
        </button>
      )}
    </div>
  );
}

function StepView({ step }: { step: AskStepEventDto }) {
  const { t } = useTranslation();
  const arguments_ = Object.entries(step.arguments)
    .map(([name, value]) => `${name}: ${value}`)
    .join(', ');
  return (
    <>
      <strong>{t(`ask.tool.${step.tool}`, { defaultValue: step.tool })}</strong>
      {arguments_ !== '' && <span>{` (${arguments_})`}</span>}
      {step.found !== undefined && <span>{` → ${t('ask.found', { count: step.found })}`}</span>}
    </>
  );
}
