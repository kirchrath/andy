/**
 * What the desktop shell (Electron) offers the page: it keeps secrets (API keys, passwords) in the key chain of the operating
 * system and hands them to the services after every start. In a browser there is no shell.
 */
export interface ShellBridge {
  saveSecret(service: string, name: string, value: string): Promise<void>;
}

interface WindowWithShell {
  andyShell?: ShellBridge;
}

/** The bridge of the shell the page runs in, or {@code undefined} in a browser. */
export function shellBridge(win: WindowWithShell = window as WindowWithShell): ShellBridge | undefined {
  return win.andyShell;
}
