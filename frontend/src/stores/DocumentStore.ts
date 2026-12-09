import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, DocumentDto, DocumentOwnerTypeDto } from '../api';
import { saveBlob, type BlobSaver } from '../services';

const LIST_PATH = '/documents';
const DOCUMENT_PATH = '/documents/{id}';
const CONTENT_PATH = '/documents/{id}/content';
const HTTP_BAD_REQUEST = 400;
const HTTP_TOO_LARGE = 413;

export type DocumentError = 'load' | 'empty' | 'tooLarge' | 'upload' | 'delete' | 'download';

interface DocumentOwner {
  type: DocumentOwnerTypeDto;
  id: string;
}

/**
 * The files of one contract or invoice: list, upload, download and delete.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class DocumentStore {
  private _documents: DocumentDto[] = [];
  private _error: DocumentError | null = null;
  private _busy = false;

  private readonly client: AndyTenantClient;
  private readonly save: BlobSaver;
  private owner: DocumentOwner | null = null;

  constructor(client: AndyTenantClient, save: BlobSaver = saveBlob) {
    this.client = client;
    this.save = save;
    makeAutoObservable<DocumentStore, 'client' | 'save' | 'owner' | 'isCurrent'>(this, {
      client: false,
      save: false,
      owner: false,
      isCurrent: false,
    });
  }

  get documents(): DocumentDto[] {
    return this._documents;
  }

  private set documents(documents: DocumentDto[]) {
    this._documents = documents;
  }

  get error(): DocumentError | null {
    return this._error;
  }

  private set error(error: DocumentError | null) {
    this._error = error;
  }

  get busy(): boolean {
    return this._busy;
  }

  private set busy(busy: boolean) {
    this._busy = busy;
  }

  /** Switches to the files of another owner and loads them. */
  async load(ownerType: DocumentOwnerTypeDto, ownerId: string): Promise<void> {
    if (this.owner?.id !== ownerId) {
      this.documents = [];
    }
    this.owner = { type: ownerType, id: ownerId };
    this.error = null;
    await this.reload(this.owner);
  }

  /** Uploads a file; returns whether it was accepted. */
  async upload(file: File): Promise<boolean> {
    const { owner } = this;
    if (owner === null) {
      return false;
    }
    this.busy = true;
    this.error = null;
    try {
      const { response } = await this.client.POST(LIST_PATH, {
        params: { query: { ownerType: owner.type, ownerId: owner.id } },
        body: { file: file as unknown as string },
        bodySerializer: (body) => {
          const form = new FormData();
          form.append('file', body?.file as unknown as Blob);
          return form;
        },
      });
      if (!response.ok) {
        this.error = this.uploadErrorOf(response.status);
        return false;
      }
    } catch {
      this.error = 'upload';
      return false;
    } finally {
      this.busy = false;
    }
    await this.reload(owner);
    return true;
  }

  async remove(document: DocumentDto): Promise<void> {
    this.error = null;
    try {
      const { response } = await this.client.DELETE(DOCUMENT_PATH, { params: { path: { id: document.id } } });
      if (!response.ok) {
        this.error = 'delete';
        return;
      }
    } catch {
      this.error = 'delete';
      return;
    }
    await this.reload({ type: document.ownerType, id: document.ownerId });
  }

  async download(document: DocumentDto): Promise<void> {
    this.error = null;
    try {
      const { data } = await this.client.GET(CONTENT_PATH, {
        params: { path: { id: document.id } },
        parseAs: 'blob',
      });
      if (data === undefined) {
        this.error = 'download';
        return;
      }
      this.save(data, document.fileName);
    } catch {
      this.error = 'download';
    }
  }

  private async reload(owner: DocumentOwner): Promise<void> {
    try {
      const { data } = await this.client.GET(LIST_PATH, {
        params: { query: { ownerType: owner.type, ownerId: owner.id } },
      });
      if (!this.isCurrent(owner)) {
        return;
      }
      if (data === undefined) {
        this.error = 'load';
        return;
      }
      this.documents = data.items;
    } catch {
      if (this.isCurrent(owner)) {
        this.error = 'load';
      }
    }
  }

  /** Only the files of the owner that is shown are kept. */
  private isCurrent(owner: DocumentOwner): boolean {
    return this.owner?.type === owner.type && this.owner.id === owner.id;
  }

  private uploadErrorOf(status: number): DocumentError {
    if (status === HTTP_BAD_REQUEST) {
      return 'empty';
    }
    return status === HTTP_TOO_LARGE ? 'tooLarge' : 'upload';
  }
}
