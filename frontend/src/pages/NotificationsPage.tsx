import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import type { NotificationDto, NotificationKindDto } from '../api';
import { PATHS, SOURCES_PATH } from '../navigation';
import { useStores } from '../stores';
import { RelativeTime } from '../ui';

/** Where a message is dealt with. */
const TARGETS: Record<NotificationKindDto, string> = {
  SOURCE_RECONNECT: SOURCES_PATH,
  TARGET_RECONNECT: PATHS.settings,
};

/** The messages of the member that need an action (the list itself is loaded by the layout). */
export const NotificationsPage = observer(function NotificationsPage() {
  const { t } = useTranslation();
  const { notificationListStore: store } = useStores();

  return (
    <section className="page">
      <h1 className="title">{t('inbox.title')}</h1>
      <p className="subtitle is-6 has-text-grey">{t('inbox.lead')}</p>
      {store.loadError && (
        <div className="notification is-danger is-light" role="alert">
          <p>{t('inbox.loadError')}</p>
          <button type="button" className="button is-small" onClick={() => void store.load()}>
            {t('inbox.retry')}
          </button>
        </div>
      )}
      {store.items.length === 0 && !store.loading && !store.loadError && (
        <p className="has-text-grey">{t('inbox.empty')}</p>
      )}
      <ul className="elements">
        {store.items.map((item) => (
          <NotificationEntry key={item.id} item={item} />
        ))}
      </ul>
    </section>
  );
});

const NotificationEntry = observer(function NotificationEntry({ item }: { item: NotificationDto }) {
  const { t, i18n } = useTranslation();
  return (
    <li className="box">
      <p className="has-text-weight-semibold">{t(`inbox.kind.${item.kind}`, { name: item.text })}</p>
      <p className="is-size-7 has-text-grey">
        <RelativeTime dateTime={item.createdDate} locale={i18n.language} />
      </p>
      <Link className="button is-small is-primary" to={TARGETS[item.kind]}>
        {t('inbox.fix')}
      </Link>
    </li>
  );
});
