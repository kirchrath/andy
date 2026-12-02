import { makeAutoObservable } from 'mobx';

import type { AndyMailClient, MailImportResultDto } from '../api';
import type { LifeAreaStore } from './LifeAreaStore';

const IMPORT_PATH = '/emails/files';
const FILE_FIELD = 'files';
const HTTP_TOO_LARGE = 413;
const EMAIL_FILE = /\.(eml|msg)$/i;

export type ImportError = 'unsupported' | 'tooLarge' | 'failed';

/**
 * Email files (.eml from most mail programs, .msg from Outlook) that the user drops into the user interface: andy-mail takes them over
 * in the life area of the quick input; they then appear in the recent inputs like fetched emails.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class EmailImportStore {
  private _importing = false;
  private _result: MailImportResultDto | null = null;
  private _error: ImportError | null = null;

  private readonly client: AndyMailClient;
  private readonly lifeAreaStore: LifeAreaStore;

  constructor(client: AndyMailClient, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<EmailImportStore, 'client' | 'lifeAreaStore'>(this, { client: false, lifeAreaStore: false });
  }

  get importing(): boolean {
    return this._importing;
  }

  private set importing(importing: boolean) {
    this._importing = importing;
  }

  get result(): MailImportResultDto | null {
    return this._result;
  }

  private set result(result: MailImportResultDto | null) {
    this._result = result;
  }

  get error(): ImportError | null {
    return this._error;
  }

  private set error(error: ImportError | null) {
    this._error = error;
  }

  /** Hands the dropped files over; files that are neither .eml nor .msg are left out and, if none is left, reported. */
  async importFiles(files: readonly File[]): Promise<void> {
    this.result = null;
    this.error = null;
    const emails = files.filter((file) => EMAIL_FILE.test(file.name));
    if (emails.length === 0) {
      this.error = 'unsupported';
      return;
    }
    const form = new FormData();
    emails.forEach((file) => {
      form.append(FILE_FIELD, file, file.name);
    });
    this.importing = true;
    try {
      const { data, response } = await this.client.POST(IMPORT_PATH, {
        params: { query: { area: this.lifeAreaStore.inputArea } },
        body: { files: [] },
        bodySerializer: () => form,
      });
      if (data === undefined) {
        this.error = response.status === HTTP_TOO_LARGE ? 'tooLarge' : 'failed';
        return;
      }
      this.result = data;
    } catch {
      this.error = 'failed';
    } finally {
      this.importing = false;
    }
  }

  /** Forgets the result of the last import, e.g. when the user starts a new one or closes the message. */
  clear(): void {
    this.result = null;
    this.error = null;
  }
}
