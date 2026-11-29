import {
  type DirectoryHandle,
  type DirectoryPicker,
  type HandleStore,
  writableDirectory,
  writeFile,
} from './directory';
import { extractMail } from './extract';
import { fileName, formatMail } from './mail';

export type SendResult = 'sent' | 'no-mail' | 'no-permission' | 'cancelled' | 'failed';

export interface SendDependencies {
  document: Document;
  store: HandleStore;
  pick: DirectoryPicker;
  now: () => Date;
}

function isAbort(error: unknown): boolean {
  return error instanceof DOMException && error.name === 'AbortError';
}

/** Sends the open email to Andy: reads it, makes sure of the directory and writes the file. */
export async function sendToAndy({ document, store, pick, now }: SendDependencies): Promise<SendResult> {
  const mail = extractMail(document);
  if (!mail) {
    return 'no-mail';
  }
  let directory: DirectoryHandle | undefined;
  try {
    directory = await writableDirectory(store, pick);
    if (!directory) {
      return 'no-permission';
    }
    const content = formatMail(mail);
    await writeFile(directory, await fileName(content, now()), content);
    return 'sent';
  } catch (error) {
    return isAbort(error) ? 'cancelled' : 'failed';
  }
}
