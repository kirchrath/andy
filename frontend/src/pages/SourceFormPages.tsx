import { ChevronLeft } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useParams } from 'react-router';

import { ID_PARAMETER, SOURCES_PATH } from '../navigation';
import { useStores } from '../stores';
import { ConfirmDeleteButton } from './ConfirmDeleteButton';
import { SourceForm } from './SourceForm';
import { SettingsLoadMessage } from './SettingsTabs';

const ICON_SIZE = 16;

const SourceNotices = observer(function SourceNotices() {
  const { t } = useTranslation();
  const { sourceStore: store } = useStores();
  if (store.error === null) {
    return null;
  }
  return (
    <p className="notification is-danger is-light" role="alert">
      {t(`sources.error.${store.error}`)}
    </p>
  );
});

const BackLink = observer(function BackLink() {
  const { t } = useTranslation();
  return (
    <Link className="element-back has-text-grey" to={SOURCES_PATH}>
      <ChevronLeft size={ICON_SIZE} aria-hidden="true" />
      <span>{t('sources.back')}</span>
    </Link>
  );
});

export const SourceNewPage = observer(function SourceNewPage() {
  const { t } = useTranslation();
  const { sourceStore: store } = useStores();
  const navigate = useNavigate();

  useEffect(() => {
    store.clearError();
  }, [store]);

  return (
    <section className="page">
      <BackLink />
      <h1 className="title">{t('sources.new')}</h1>
      <SourceNotices />
      <SourceForm
        saving={store.saving}
        onCreate={(source) =>
          void store.create(source).then((created) => {
            if (created) {
              void navigate(SOURCES_PATH);
            }
          })
        }
      />
    </section>
  );
});

export const SourceEditPage = observer(function SourceEditPage() {
  const { t } = useTranslation();
  const { sourceStore: store } = useStores();
  const navigate = useNavigate();
  // The route always contains the parameter.
  const id = String(useParams()[ID_PARAMETER]);

  useEffect(() => {
    store.clearError();
    void store.load();
  }, [store]);

  const source = store.find(id);
  const done = (saved: boolean) => {
    if (saved) {
      void navigate(SOURCES_PATH);
    }
  };

  return (
    <section className="page">
      <BackLink />
      {source === undefined ? (
        store.loadState === 'loaded' ? (
          <div className="box">
            <h1 className="title is-4">{t('sources.notFound')}</h1>
            <p className="has-text-grey">{t('sources.notFoundText')}</p>
          </div>
        ) : (
          <SettingsLoadMessage state={store.loadState} onRetry={() => void store.load()} />
        )
      ) : (
        <>
          <h1 className="title">{source.name}</h1>
          <SourceNotices />
          <SourceForm
            // A new version resets the form to the stored state.
            key={source.audit.version}
            source={source}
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
