import { Bell } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { NOTIFICATIONS_PATH } from '../navigation';
import { useStores } from '../stores';

const ICON_SIZE = 20;

/** The bell of the header: a link to the messages with their number. */
export const NotificationBell = observer(function NotificationBell() {
  const { t } = useTranslation();
  const { notificationListStore: store } = useStores();
  const count = store.items.length;

  return (
    <Link className="button is-ghost notification-bell" to={NOTIFICATIONS_PATH} aria-label={t('inbox.bell', { count })}>
      <Bell size={ICON_SIZE} aria-hidden="true" />
      {count > 0 && <span className="tag is-danger is-rounded">{count}</span>}
    </Link>
  );
});
