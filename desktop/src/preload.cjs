'use strict';

// The preload script of the window. It must be CommonJS: with the sandbox on, Electron loads it with its own `require` and cannot
// load ES modules (the shell itself is one), so an ES module would silently not run and `window.andyShell` would be missing.
const { contextBridge, ipcRenderer } = require('electron');

/** What the page may ask of the shell: hand over a secret (it ends up in the key chain, not in the page). */
contextBridge.exposeInMainWorld('andyShell', {
  saveSecret: (service, name, value) => ipcRenderer.invoke('andy:saveSecret', service, name, value),
});
