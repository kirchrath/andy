import { fireEvent, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { CONTRACT, DOCUMENT, fakeRootStore, renderApp } from '../test';

async function renderCard(documents = [DOCUMENT]) {
  const fakes = fakeRootStore(undefined, { contract: CONTRACT, documentList: { items: documents } });
  const rendered = await renderApp('/finance/contracts/contract-1', { rootStore: fakes.rootStore });
  await screen.findByRole('heading', { level: 2, name: 'Dokumente' });
  return { ...fakes, ...rendered };
}

describe('DocumentCard', () => {
  it('that opening a contract should result into its documents with their size', async () => {
    // when
    const { andyDocument } = await renderCard();

    // then
    expect(andyDocument.GET).toHaveBeenCalledWith('/documents', {
      params: { query: { ownerType: 'CONTRACT', ownerId: 'contract-1' } },
    });
    expect(await screen.findByText('contract.pdf')).toBeInTheDocument();
    expect(screen.getByText('2 KB')).toBeInTheDocument();
  });

  it('that no documents should result into a hint', async () => {
    // when
    await renderCard([]);

    // then
    expect(await screen.findByText('Noch keine Dokumente.')).toBeInTheDocument();
  });

  it('that sizes should result into the matching unit', async () => {
    // when
    await renderCard([
      { ...DOCUMENT, id: 'a', fileName: 'small.txt', size: 12 },
      { ...DOCUMENT, id: 'b', fileName: 'big.bin', size: 5 * 1024 * 1024 },
    ]);

    // then
    expect(await screen.findByText('12 B')).toBeInTheDocument();
    expect(screen.getByText('5 MB')).toBeInTheDocument();
  });

  it('that choosing files should result into one upload per file', async () => {
    // given
    const { andyDocument } = await renderCard();
    await screen.findByText('contract.pdf');
    const files = [new File(['a'], 'a.pdf'), new File(['b'], 'b.pdf')];

    // when
    await userEvent.upload(screen.getByLabelText('Dateien auswählen'), files);

    // then
    await screen.findByText('contract.pdf');
    expect(andyDocument.POST).toHaveBeenCalledTimes(2);
  });

  it('that the upload button should result into the file choice', async () => {
    // given
    await renderCard();
    const input = screen.getByLabelText('Dateien auswählen');
    let clicked = false;
    input.addEventListener('click', () => (clicked = true));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Hochladen' }));

    // then
    expect(clicked).toBe(true);
  });

  it('that choosing no file should result into no upload', async () => {
    // given
    const { andyDocument } = await renderCard();

    // when
    fireEvent.change(screen.getByLabelText('Dateien auswählen'), { target: { files: [] } });

    // then
    expect(andyDocument.POST).not.toHaveBeenCalled();
  });

  it('that deleting a document should result into a request', async () => {
    // given
    const { andyDocument } = await renderCard();

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'contract.pdf löschen' }));

    // then
    expect(andyDocument.DELETE).toHaveBeenCalledWith('/documents/{id}', { params: { path: { id: 'doc-1' } } });
  });

  it('that downloading a document should result into a request for its content', async () => {
    // given
    const { andyDocument } = await renderCard();
    URL.createObjectURL = () => 'blob:x';
    URL.revokeObjectURL = () => undefined;

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'contract.pdf herunterladen' }));

    // then
    expect(andyDocument.GET).toHaveBeenCalledWith('/documents/{id}/content', {
      params: { path: { id: 'doc-1' } },
      parseAs: 'blob',
    });
  });

  it('that a failing list should result into an error instead of the hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: CONTRACT });
    fakes.andyDocument.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await renderApp('/finance/contracts/contract-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Die Dokumente konnten nicht geladen werden.')).toBeInTheDocument();
    expect(screen.queryByText('Noch keine Dokumente.')).toBeNull();
  });
});
