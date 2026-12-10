import { ChevronLeft } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useParams } from 'react-router';

import { ID_PARAMETER, TARGETS_PATH } from '../navigation';
import { useStores } from '../stores';
import { ConfirmDeleteButton } from './ConfirmDeleteButton';
import { SettingsLoadMessage } from './SettingsTabs';
import { TargetForm } from './TargetForm';

const ICON_SIZE = 16;

const TargetNotices = observer(function TargetNotices() {
  const { t } = useTranslation();
  const { targetStore: store } = useStores();
  if (store.error === null) {
    return null;
  }
  return (
    <p className="notification is-danger is-light" role="alert">
      {t(`targets.error.${store.error}`)}
    </p>
  );
});

const TargetsBackLink = observer(function TargetsBackLink() {
  const { t } = useTranslation();
  return (
    <Link className="element-back has-text-grey" to={TARGETS_PATH}>
      <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
      <span>{t('targets.back')}</span>
    </Link>
  );
});

export const TargetNewPage = observer(function TargetNewPage() {
  const { t } = useTranslation();
  const { targetStore: store } = useStores();
  const navigate = useNavigate();

  useEffect(() => {
    store.clearError();
  }, [store]);

  return (
    <section className="page">
      <TargetsBackLink />
      <h1 className="title">{t('targets.new')}</h1>
      <TargetNotices />
      <TargetForm
        saving={store.saving}
        onCreate={(target) =>
          void store.create(target).then((created) => {
            if (created) {
              void navigate(TARGETS_PATH);
            }
          })
        }
      />
    </section>
  );
});

export const TargetEditPage = observer(function TargetEditPage() {
  const { t } = useTranslation();
  const { targetStore: store } = useStores();
  const navigate = useNavigate();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    store.clearError();
    void store.load();
  }, [store]);

  const target = store.find(id);
  const done = (saved: boolean) => {
    if (saved) {
      void navigate(TARGETS_PATH);
    }
  };

  return (
    <section className="page">
      <TargetsBackLink />
      {target === undefined ? (
        store.loadState === 'loaded' ? (
          <div className="box">
            <h1 className="title is-4">{t('targets.notFound')}</h1>
            <p className="has-text-grey">{t('targets.notFoundText')}</p>
          </div>
        ) : (
          <SettingsLoadMessage state={store.loadState} onRetry={() => void store.load()} />
        )
      ) : (
        <>
          <h1 className="title">{target.name}</h1>
          <TargetNotices />
          <TargetForm
            // A new version resets the form to the stored state.
            key={target.audit.version}
            target={target}
            saving={store.saving}
            onUpdate={(update) => void store.update(id, update).then(done)}
          />
          <div className="buttons is-right">
            <ConfirmDeleteButton busy={store.saving} onConfirm={() => void store.remove(id).then(done)} />
          </div>
        </>
      )}
    </section>
  );
});
