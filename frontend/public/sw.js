// Shows the notifications that the Andy service pushes while no tab of Andy is open.
const TEXTS = {
  de: { SOURCE_RECONNECT: 'Quelle neu verbinden', TARGET_RECONNECT: 'Ziel neu verbinden', fallback: 'Neue Meldung' },
  en: { SOURCE_RECONNECT: 'Reconnect source', TARGET_RECONNECT: 'Reconnect target', fallback: 'New alert' },
};

function titleOf(kind) {
  const texts = self.navigator.language.startsWith('de') ? TEXTS.de : TEXTS.en;
  return texts[kind] ?? texts.fallback;
}

self.addEventListener('push', (event) => {
  const { kind, text } = event.data ? event.data.json() : {};
  event.waitUntil(
    self.registration.showNotification(titleOf(kind), {
      body: text,
      tag: kind,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
    }),
  );
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
      const open = windows.find((window) => 'focus' in window);
      return open ? open.focus() : self.clients.openWindow('/');
    }),
  );
});
