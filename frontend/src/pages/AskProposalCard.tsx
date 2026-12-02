import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { useStores, type ProposalCard } from '../stores';
import { AskTagsField } from './AskTagsField';
import { ProjectSelect } from './ProjectSelect';

/** A proposal of Andy as a card: the user may change it, then apply or discard it. */
export const AskProposalCard = observer(function AskProposalCard({ card }: { card: ProposalCard }) {
  const { t } = useTranslation();
  const { askStore: store } = useStores();
  const { proposal } = card;
  const { area } = store;
  const open = card.state === 'open';
  const id = `proposal-${String(card.id)}`;
  const change = proposal.elementTitle === undefined ? null : <strong>{proposal.elementTitle}</strong>;

  return (
    <div className={`box ask-proposal is-${card.state}`} role="group" aria-label={t(`ask.proposal.${proposal.type}`)}>
      <p className="ask-proposal-title">
        {t(`ask.proposal.${proposal.type}`)} {change}
      </p>
      {proposal.type === 'CREATE' && (
        <div className="field">
          <label className="label" htmlFor={id}>
            {t('ask.proposal.text')}
          </label>
          <textarea
            id={id}
            className="textarea"
            rows={2}
            value={proposal.text ?? ''}
            disabled={!open}
            onChange={(event) => {
              store.updateProposal(card.id, { text: event.target.value });
            }}
          />
        </div>
      )}
      {proposal.type === 'CHANGE_TAGS' && (
        <>
          <AskTagsField
            id={`${id}-add`}
            label={t('ask.proposal.addTags')}
            value={proposal.addTags ?? []}
            disabled={!open}
            onCommit={(addTags) => {
              store.updateProposal(card.id, { addTags });
            }}
          />
          <AskTagsField
            id={`${id}-remove`}
            label={t('ask.proposal.removeTags')}
            value={proposal.removeTags ?? []}
            disabled={!open}
            onCommit={(removeTags) => {
              store.updateProposal(card.id, { removeTags });
            }}
          />
        </>
      )}
      {proposal.type === 'SET_PROJECT' && area !== null && open && (
        <ProjectSelect
          id={id}
          label={t('ask.proposal.project')}
          area={area}
          value={proposal.projectId}
          onChange={(projectId) => {
            store.changeProposalProject(card.id, projectId);
          }}
        />
      )}
      {proposal.type === 'SET_PROJECT' && !open && <p>{proposal.projectName ?? t('ask.proposal.noProject')}</p>}
      <div className="buttons">
        {open && (
          <>
            <button
              type="button"
              className="button is-primary is-small"
              onClick={() => void store.applyProposal(card.id)}
            >
              {t('ask.proposal.apply')}
            </button>
            <button
              type="button"
              className="button is-small"
              onClick={() => {
                store.discardProposal(card.id);
              }}
            >
              {t('ask.proposal.discard')}
            </button>
          </>
        )}
        {card.state === 'applying' && <span className="has-text-grey">{t('ask.proposal.applying')}</span>}
        {card.state === 'done' && card.path !== null && <Link to={card.path}>{t('ask.proposal.show')}</Link>}
        {card.state === 'discarded' && <span className="has-text-grey">{t('ask.proposal.discarded')}</span>}
      </div>
      {card.state === 'conflict' && (
        <p className="help is-danger" role="alert">
          {t('ask.proposal.conflict')}
        </p>
      )}
      {card.state === 'failed' && (
        <p className="help is-danger" role="alert">
          {t('ask.proposal.failed')}
        </p>
      )}
    </div>
  );
});
