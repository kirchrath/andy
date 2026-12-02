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
const TRAY_ICON = 'tray.png';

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
  if (!app.requestSingleInstanceLock()) {
    app.quit();
    return;
  }
  app.on('second-instance', showWindow);
  await app.whenReady();

  const token = createToken();
  const port = await freePort();
  const address = `http://${LOOPBACK}:${String(port)}`;
  const userData = app.getPath('userData');
  await mkdir(userData, { recursive: true });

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
  tray = new Tray(nativeImage.createFromPath(join(import.meta.dirname, '..', 'assets', TRAY_ICON)));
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
