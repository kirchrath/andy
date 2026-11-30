import { contextBridge, ipcRenderer } from 'electron';

/** What the page may ask of the shell: hand over a secret (it ends up in the key chain, not in the page). */
contextBridge.exposeInMainWorld('andyShell', {
  saveSecret: (service: string, name: string, value: string): Promise<void> =>
    ipcRenderer.invoke('andy:saveSecret', service, name, value) as Promise<void>,
});
