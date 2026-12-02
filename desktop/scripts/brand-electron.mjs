// On macOS the name in the menu bar and the Dock comes from the Electron.app of node_modules, not from the application.
// In development (no packaged app) the name of that bundle is changed to "Andy". Idempotent; other systems: nothing to do.
import { readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';

const NAME = 'Andy';

if (process.platform === 'darwin') {
  const electronPath = createRequire(import.meta.url)('electron');
  // .../Electron.app/Contents/MacOS/Electron -> .../Electron.app/Contents/Info.plist
  const plist = join(dirname(dirname(electronPath)), 'Info.plist');
  let content = readFileSync(plist, 'utf8');
  for (const key of ['CFBundleName', 'CFBundleDisplayName']) {
    content = content.replace(new RegExp(`(<key>${key}</key>\\s*<string>)[^<]*(</string>)`), `$1${NAME}$2`);
  }
  writeFileSync(plist, content);
}
