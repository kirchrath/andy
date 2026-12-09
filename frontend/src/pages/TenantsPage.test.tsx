import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { fakeAndyClient, fakeRootStore, renderApp } from '../test';

function refused(status: number) {
  return Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status }) });
}

async function renderTenants(localTenants = true, tenants?: Parameters<typeof fakeAndyClient>[0]) {
  const fakes = fakeRootStore(undefined, { localTenants });
  if (tenants !== undefined) {
    fakes.andy.GET.mockImplementation(fakeAndyClient(tenants).GET);
  }
  await fakes.rootStore.tenantStore.load();
  await renderApp('/settings/tenants', { rootStore: fakes.rootStore });
  return fakes;
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('TenantsPage', () => {
  it('that the server edition should have no tab for the tenants', async () => {
    // given
    const fakes = fakeRootStore();

    // when
    await renderApp('/settings/element-types', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('link', { name: 'Element-Typen' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Mandanten' })).toBeNull();
  });

  it('that the local edition should offer the tab and list the tenants with the open one marked', async () => {
    // given / when
    await renderTenants();

    // then
    expect(screen.getByRole('link', { name: 'Mandanten' })).toBeInTheDocument();
    const names = screen.getAllByRole('textbox', { name: 'Name' });
    expect(names.map((input) => (input as HTMLInputElement).value)).toEqual(['Family', 'Work']);
    expect(screen.getByText('Geöffnet')).toBeInTheDocument();
    expect(screen.getByText(/gehen alle Daten des Mandanten sofort und endgültig verloren/)).toBeInTheDocument();
  });

  it('that creating a tenant should send the name, clear the field and refuse an empty name', async () => {
    // given
    const fakes = await renderTenants();
    const field = screen.getByRole('textbox', { name: 'Neuer Mandant' });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(screen.getByText('Bitte gib einen Namen ein.')).toBeInTheDocument();
    expect(fakes.andyLocal.POST).not.toHaveBeenCalled();

    // when
    await userEvent.type(field, '  Garden ');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(fakes.andyLocal.POST).toHaveBeenCalledWith('/tenants', { body: { name: 'Garden' } });
    expect(field).toHaveValue('');
    expect(screen.queryByText('Bitte gib einen Namen ein.')).toBeNull();
  });

  it('that a failing creation should keep the name and show an error', async () => {
    // given
    const fakes = await renderTenants();
    fakes.andyLocal.POST.mockResolvedValueOnce(await refused(500));
    const field = screen.getByRole('textbox', { name: 'Neuer Mandant' });

    // when
    await userEvent.type(field, 'Garden');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Die Änderung konnte nicht gespeichert werden.');
    expect(field).toHaveValue('Garden');
  });

  it('that renaming should be possible only for a changed, non-empty name', async () => {
    // given
    const fakes = await renderTenants();
    const [family] = screen.getAllByRole('textbox', { name: 'Name' }) as [HTMLInputElement];
    const [rename] = screen.getAllByRole('button', { name: 'Umbenennen' }) as [HTMLButtonElement];
    expect(rename).toBeDisabled();

    // when
    await userEvent.clear(family);
    const emptyDisabled = rename.disabled;
    await userEvent.type(family, ' Home ');
    await userEvent.click(rename);

    // then
    expect(emptyDisabled).toBe(true);
    expect(fakes.andyLocal.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: 'tenant-1' } },
      body: { name: 'Home' },
    });
  });

  it('that deleting another tenant should ask once, send the request and stay in the open tenant', async () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });
    const fakes = await renderTenants();
    const [, deleteWork] = screen.getAllByRole('button', { name: 'Löschen' }) as [HTMLElement, HTMLElement];

    // when
    await userEvent.click(deleteWork);
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(fakes.andyLocal.DELETE).toHaveBeenCalledWith('/tenants/{id}', { params: { path: { id: 'tenant-2' } } });
    expect(assign).not.toHaveBeenCalled();
  });

  it('that deleting the open tenant should open another one', async () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });
    const fakes = await renderTenants();
    const [deleteFamily] = screen.getAllByRole('button', { name: 'Löschen' }) as [HTMLElement];
    fakes.andy.GET.mockResolvedValueOnce({
      data: [{ id: 'tenant-2', name: 'Work', role: 'OWNER' }],
      error: undefined,
      response: new Response(null, { status: 200 }),
    });

    // when
    await userEvent.click(deleteFamily);
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(assign).toHaveBeenCalledWith('/t/tenant-2/');
  });

  it('that a refused deletion of the last tenant should show the hint and a failing one an error', async () => {
    // given
    const fakes = await renderTenants();
    fakes.andyLocal.DELETE.mockResolvedValueOnce(await refused(409)).mockResolvedValueOnce(await refused(500));
    const [, deleteWork] = screen.getAllByRole('button', { name: 'Löschen' }) as [HTMLElement, HTMLElement];

    // when
    await userEvent.click(deleteWork);
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Der letzte Mandant wird nicht gelöscht.');

    // when
    await userEvent.click(screen.getAllByRole('button', { name: 'Löschen' })[1] as HTMLElement);
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Die Änderung konnte nicht gespeichert werden.');
  });

  it('that the only tenant should have no delete button and show the hint', async () => {
    // given / when
    await renderTenants(true, [{ id: 'tenant-1', name: 'Family', role: 'OWNER' }]);

    // then
    expect(screen.queryByRole('button', { name: 'Löschen' })).toBeNull();
    expect(screen.getByText('Der letzte Mandant kann nicht gelöscht werden.')).toBeInTheDocument();
  });

  it('that opening another tenant should switch to it', async () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });
    await renderTenants();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Öffnen' }));

    // then
    expect(assign).toHaveBeenCalledWith('/t/tenant-2/');
  });
});
