const ENABLED_KEY = 'andy-auto-pickup';
const SEEN_KEY = 'andy-auto-pickup-seen';
/** The emails that were sent are remembered up to this number, the oldest are forgotten first. */
export const MAX_SEEN = 500;

export interface KeyValueStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
}

export interface Settings {
  enabled(): boolean;
  setEnabled(enabled: boolean): void;
  isSeen(id: string): boolean;
  markSeen(...ids: string[]): void;
}

function readSeen(storage: KeyValueStorage): string[] {
  try {
    const parsed: unknown = JSON.parse(storage.getItem(SEEN_KEY) ?? '[]');
    return Array.isArray(parsed) ? parsed.filter((entry): entry is string => typeof entry === 'string') : [];
  } catch {
    return [];
  }
}

/** The switch of the automatic pickup and the entries that were picked up already, kept in the browser. */
export function createSettings(storage: KeyValueStorage): Settings {
  return {
    enabled: () => storage.getItem(ENABLED_KEY) === 'true',
    setEnabled: (enabled) => {
      storage.setItem(ENABLED_KEY, String(enabled));
    },
    isSeen: (id) => readSeen(storage).includes(id),
    markSeen: (...ids) => {
      const seen = readSeen(storage);
      const added = ids.filter((id) => !seen.includes(id));
      storage.setItem(SEEN_KEY, JSON.stringify([...seen, ...added].slice(-MAX_SEEN)));
    },
  };
}
