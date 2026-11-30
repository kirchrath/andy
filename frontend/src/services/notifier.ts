/** What the browser says about showing notifications of the operating system. */
export type NotifierPermission = 'unsupported' | 'default' | 'granted' | 'denied';

export interface NotificationContent {
  title: string;
  body: string;
  /** Notifications with the same tag replace each other, so one alert is shown once. */
  tag: string;
}

/** Notifications of the operating system, shown by the browser while Andy is open in a tab or window. */
export interface Notifier {
  permission: () => NotifierPermission;
  /** Asks the user for the permission; only allowed as a reaction to a click. */
  request: () => Promise<NotifierPermission>;
  show: (content: NotificationContent, onClick: () => void) => void;
}

function supported(): boolean {
  return 'Notification' in window;
}

export const browserNotifier: Notifier = {
  permission: () => (supported() ? Notification.permission : 'unsupported'),
  request: async () => (supported() ? await Notification.requestPermission() : 'unsupported'),
  show: ({ title, body, tag }, onClick) => {
    const notification = new Notification(title, { body, tag, icon: '/favicon.svg' });
    notification.onclick = () => {
      notification.close();
      onClick();
    };
  },
};
