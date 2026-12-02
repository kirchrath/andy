import { spawn } from 'node:child_process';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { join } from 'node:path';

import { app, BrowserWindow, dialog, ipcMain, Menu, nativeImage, safeStorage, session, shell, Tray } from 'electron';

import { andyLocalCommand } from './command.ts';
import { resolvePaths } from './paths.ts';
import { freePort } from './ports.ts';
import { waitUntilReady } from './readiness.ts';
import { pushSecret, pushSecrets, recipients } from './secretPush.ts';
import { SecretVault } from './secrets.ts';
import { healthUrls } from './services.ts';
import { Supervisor } from './supervisor.ts';
import { createToken } from './token.ts';

const LOOPBACK = '127.0.0.1';
const SECRETS_FILE = 'secrets.bin';
const ASSETS = join(import.meta.dirname, '..', 'assets');
/** The icon of the window (taskbar, task switcher) and of the Dock. */
const APP_ICON = join(ASSETS, 'icon.png');
/** macOS wants a black glyph with transparency ("Template", with @2x) that it colours for the menu bar; elsewhere the coloured icon. */
const TRAY_ICON = join(ASSETS, process.platform === 'darwin' ? 'trayTemplate.png' : 'tray.png');

let window: BrowserWindow | undefined;
let tray: Tray | undefined;
let quitting = false;

function showWindow(): void {
  window?.show();
  window?.focus();
}

function createWindow(address: string, token: string): BrowserWindow {
  const created = new BrowserWindow({
    width: 1280,
    height: 860,
    title: 'Andy',
    icon: APP_ICON,
    webPreferences: {
      preload: join(import.meta.dirname, 'preload.cjs'),
      contextIsolation: true,
      sandbox: true,
      nodeIntegration: false,
    },
  });
  // The window stays in the tray when it is closed, so that the notifications go on (alerts, appointments, new tasks).
  created.on('close', (event) => {
    if (!quitting) {
      event.preventDefault();
      created.hide();
    }
  });
  // Only the application itself is shown in the window; links to other sites open in the browser.
  created.webContents.setWindowOpenHandler(({ url }) => {
    void shell.openExternal(url);
    return { action: 'deny' };
  });
  created.webContents.on('will-navigate', (event, url) => {
    if (!url.startsWith(address)) {
      event.preventDefault();
      void shell.openExternal(url);
    }
  });
  void created.loadURL(`${address}/#token=${token}`);
  return created;
}

async function start(): Promise<void> {
  // The name of the application (menus, notifications) is Andy; the data stays where it is (the folder is named after the package).
  app.setPath('userData', app.getPath('userData'));
  app.setName('Andy');
  if (!app.requestSingleInstanceLock()) {
    app.quit();
    return;
  }
  app.on('second-instance', showWindow);
  await app.whenReady();
  // macOS shows the icon of the Dock from the window icon only for packaged apps; in development it has to be set.
  app.dock?.setIcon(APP_ICON);
  // Windows shows notifications only for an app with an id.
  app.setAppUserModelId('de.kirchrath.andy');

  const token = createToken();
  const userData = app.getPath('userData');
  await mkdir(userData, { recursive: true });
  // The same port as at the last start, so that the settings of the page (e.g. notifications) are kept.
  const portFile = join(userData, 'port');
  const lastPort = Number(await readFile(portFile, 'utf8').catch(() => ''));
  const port = await freePort(Number.isInteger(lastPort) && lastPort > 0 ? lastPort : undefined);
  await writeFile(portFile, String(port));
  const address = `http://${LOOPBACK}:${String(port)}`;

  const vault = new SecretVault(
    join(userData, SECRETS_FILE),
    {
      encrypt: (plain) => safeStorage.encryptStringAsync(plain),
      decrypt: async (encrypted) => (await safeStorage.decryptStringAsync(encrypted)).result,
    },
    {
      read: (file) => readFile(file).catch(() => undefined),
      write: (file, content) => writeFile(file, content),
    },
  );
  ipcMain.handle('andy:saveSecret', async (_event, service: string, name: string, value: string) => {
    await vault.save(service, name, value);
    for (const entry of recipients({ service, name, value })) {
      await pushSecret(entry, address, token);
    }
  });

  const supervisor = new Supervisor(spawn, (code) => {
    if (!quitting) {
      dialog.showErrorBox('Andy', `Andy wurde unerwartet beendet (Code ${String(code)}).`);
      app.quit();
    }
  });
  app.on('before-quit', (event) => {
    if (!quitting) {
      quitting = true;
      event.preventDefault();
      void supervisor.stop().then(() => {
        app.quit();
      });
    }
  });

  supervisor.start(
    andyLocalCommand({
      paths: resolvePaths(process.env, join(import.meta.dirname, '..')),
      dataDirectory: join(userData, 'data'),
      token,
      port,
    }),
  );
  if (!(await waitUntilReady(healthUrls(address)))) {
    dialog.showErrorBox('Andy', 'Andy konnte nicht gestartet werden.');
    app.quit();
    return;
  }
  await pushSecrets(await vault.all(), address, token);

  // Only the application itself may ask for notifications (the page shows them for alerts, appointments and new tasks).
  session.defaultSession.setPermissionRequestHandler((_contents, permission, callback) => {
    callback(permission === 'notifications');
  });
  window = createWindow(address, token);
  tray = new Tray(nativeImage.createFromPath(TRAY_ICON));
  tray.setToolTip('Andy');
  tray.setContextMenu(
    Menu.buildFromTemplate([
      { label: 'Andy öffnen', click: showWindow },
      { type: 'separator' },
      {
        label: 'Beenden',
        click: () => {
          app.quit();
        },
      },
    ]),
  );
  tray.on('click', showWindow);
}

void start();
