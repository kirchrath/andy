import { Bell } from 'lucide-react';
import { observer } from 'mobx-react-lite';
import { useTranslation } from 'react-i18next';

import { useStores } from '../stores';

const ICON_SIZE = 16;

/** Switches the notifications of the operating system for new alerts, new tasks and appointments about to begin on or off on this device. */
export const NotificationSettings = observer(function NotificationSettings() {
  const { t } = useTranslation();
  const { notificationSettingsStore: store } = useStores();
  const unavailable = !store.supported || store.blocked;

  return (
    <div className="dropdown-item notification-settings">
      <label className="checkbox">
        <input
          type="checkbox"
          checked={store.active}
          disabled={unavailable}
          onChange={(event) => {
            if (event.target.checked) {
              void store.enable();
            } else {
              store.disable();
            }
          }}
        />
        <Bell size={ICON_SIZE} aria-hidden="true" />
        <span>{t('notifications.alerts')}</span>
      </label>
      {!store.supported && <p className="help">{t('notifications.unsupported')}</p>}
      {store.blocked && <p className="help">{t('notifications.blocked')}</p>}
    </div>
  );
});
