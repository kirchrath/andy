import { describe, expect, it, vi } from 'vitest';

import { DOCUMENT, fakeAndyDocumentClient } from '../test';
import { DocumentStore } from './DocumentStore';

function createStore(list = { items: [DOCUMENT] }) {
  const andyDocument = fakeAndyDocumentClient(list);
  const save = vi.fn();
  return { store: new DocumentStore(andyDocument.client, save), andyDocument, save };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

const FILE = new File(['x'], 'contract.pdf');

describe('DocumentStore', () => {
  it('that loading should result into the files of the owner', async () => {
    // given
    const { store, andyDocument } = createStore();

    // when
    await store.load('CONTRACT', 'contract-1');

    // then
    expect(andyDocument.GET).toHaveBeenCalledWith('/documents', {
      params: { query: { ownerType: 'CONTRACT', ownerId: 'contract-1' } },
    });
    expect(store.documents).toEqual([DOCUMENT]);
    expect(store.error).toBeNull();
  });

  it('that another owner should result into an empty list until its files are loaded', async () => {
    // given
    const { store, andyDocument } = createStore();
    await store.load('CONTRACT', 'contract-1');
    andyDocument.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load('INVOICE', 'invoice-1');

    // then
    expect(store.documents).toEqual([]);
    expect(store.error).toBe('load');

    // when
    await store.load('INVOICE', 'invoice-1');

    // then
    expect(store.error).toBeNull();
  });

  it('that an unreachable service while loading should result into a load error', async () => {
    // given
    const { store, andyDocument } = createStore();
    andyDocument.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load('CONTRACT', 'contract-1');

    // then
    expect(store.error).toBe('load');
  });

  it('that a late answer for a previous owner should result into the latest owner only', async () => {
    // given
    const { store, andyDocument } = createStore();
    let resolveFirst: (value: unknown) => void = () => undefined;
    andyDocument.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)) as never);
    let rejectSecond: (reason: Error) => void = () => undefined;
    andyDocument.GET.mockReturnValueOnce(new Promise((_, reject) => (rejectSecond = reject)) as never);

    // when
    const first = store.load('CONTRACT', 'first');
    const second = store.load('CONTRACT', 'second');
    resolveFirst({ data: undefined, error: undefined, response: new Response(null, { status: 500 }) });
    await first;
    rejectSecond(new Error('late'));
    await second;
    const third = store.load('CONTRACT', 'third');
    const fourth = store.load('CONTRACT', 'fourth');
    await Promise.all([third, fourth]);

    // then
    expect(store.error).toBeNull();
    expect(store.documents).toEqual([DOCUMENT]);
  });

  it('that uploading a file should result into a multipart request and a reloaded list', async () => {
    // given
    const { store, andyDocument } = createStore();
    await store.load('CONTRACT', 'contract-1');

    // when
    const accepted = await store.upload(FILE);

    // then
    expect(accepted).toBe(true);
    expect(andyDocument.POST).toHaveBeenCalledOnce();
    const [path, options] = andyDocument.POST.mock.calls[0] as unknown as [
      string,
      { params: unknown; bodySerializer: (body: { file: File }) => FormData },
    ];
    expect(path).toBe('/documents');
    expect(options.params).toEqual({ query: { ownerType: 'CONTRACT', ownerId: 'contract-1' } });
    expect(options.bodySerializer({ file: FILE }).get('file')).toBeInstanceOf(File);
    expect(andyDocument.GET).toHaveBeenCalledTimes(2);
    expect(store.busy).toBe(false);
  });

  it('that uploading without an owner should result into nothing', async () => {
    // given
    const { store, andyDocument } = createStore();

    // when / then
    expect(await store.upload(FILE)).toBe(false);
    expect(andyDocument.POST).not.toHaveBeenCalled();
  });

  it('that a refused upload should result into the matching error', async () => {
    // given
    const { store, andyDocument } = createStore();
    await store.load('CONTRACT', 'contract-1');

    for (const [code, error] of [
      [400, 'empty'],
      [413, 'tooLarge'],
      [500, 'upload'],
    ] as const) {
      // given
      andyDocument.POST.mockResolvedValueOnce(status(code));

      // when / then
      expect(await store.upload(FILE)).toBe(false);
      expect(store.error).toBe(error);
    }

    // given
    andyDocument.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.upload(FILE)).toBe(false);
    expect(store.error).toBe('upload');
    expect(store.busy).toBe(false);
  });

  it('that deleting a file should result into a request and a reloaded list', async () => {
    // given
    const { store, andyDocument } = createStore();
    await store.load('CONTRACT', 'contract-1');

    // when
    await store.remove(DOCUMENT);

    // then
    expect(andyDocument.DELETE).toHaveBeenCalledWith('/documents/{id}', { params: { path: { id: 'doc-1' } } });
    expect(andyDocument.GET).toHaveBeenCalledTimes(2);
    expect(store.documents).toEqual([DOCUMENT]);
  });

  it('that a failing deletion should result into an error and no reload', async () => {
    // given
    const { store, andyDocument } = createStore();
    await store.load('CONTRACT', 'contract-1');
    andyDocument.DELETE.mockResolvedValueOnce(status(500));

    // when
    await store.remove(DOCUMENT);

    // then
    expect(store.error).toBe('delete');

    // given
    andyDocument.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.remove(DOCUMENT);

    // then
    expect(store.error).toBe('delete');
    expect(andyDocument.GET).toHaveBeenCalledTimes(1);
  });

  it('that downloading a file should result into the content handed to the browser', async () => {
    // given
    const { store, andyDocument, save } = createStore();

    // when
    await store.download(DOCUMENT);

    // then
    expect(andyDocument.GET).toHaveBeenCalledWith('/documents/{id}/content', {
      params: { path: { id: 'doc-1' } },
      parseAs: 'blob',
    });
    expect(save).toHaveBeenCalledWith(expect.any(Blob), 'contract.pdf');
  });

  it('that a failing download should result into an error', async () => {
    // given
    const { store, andyDocument, save } = createStore();
    andyDocument.GET.mockResolvedValueOnce(status(404));

    // when
    await store.download(DOCUMENT);

    // then
    expect(store.error).toBe('download');

    // given
    andyDocument.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.download(DOCUMENT);

    // then
    expect(store.error).toBe('download');
    expect(save).not.toHaveBeenCalled();
  });

  it('that a store without a saver should result into the browser download as default', () => {
    // when
    const store = new DocumentStore(fakeAndyDocumentClient().client);

    // then
    expect(store.documents).toEqual([]);
  });

  it('that a late failure for a previous owner should result into no error', async () => {
    // given
    const { store, andyDocument } = createStore();
    let rejectFirst: (reason: Error) => void = () => undefined;
    andyDocument.GET.mockReturnValueOnce(new Promise((_, reject) => (rejectFirst = reject)) as never);

    // when
    const first = store.load('CONTRACT', 'contract-1');
    await store.load('INVOICE', 'invoice-1');
    rejectFirst(new Error('late'));
    await first;

    // then
    expect(store.error).toBeNull();
    expect(store.documents).toEqual([DOCUMENT]);
  });
});
