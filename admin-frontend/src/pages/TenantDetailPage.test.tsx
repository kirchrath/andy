import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { fakeAndyAdminClient, fakeRootStore, renderApp, respond, TENANT, TENANT_ID, withStatus } from '../test';

const PATH = `/tenants/${TENANT_ID}`;

async function renderDetail(andyAdmin = fakeAndyAdminClient()) {
  const rendered = await renderApp(PATH, { rootStore: fakeRootStore(andyAdmin).rootStore });
  await screen.findByRole('heading', { name: 'Family Example' });
  return { ...rendered, andyAdmin };
}

describe('TenantDetailPage', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('that a tenant should result into its details, the actions of its status and the edit form', async () => {
    // when
    await renderDetail();

    // then
    expect(screen.getByText('Aktiv')).toBeInTheDocument();
    expect(screen.getByText('owner@example.test')).toBeInTheDocument();
    expect(screen.getAllByText('10 MiB')).toHaveLength(2);
    expect(screen.getByRole('button', { name: 'Sperren' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Löschung beantragen' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Entsperren' })).not.toBeInTheDocument();
    expect(screen.getByLabelText('Name')).toHaveValue('Family Example');
    expect(screen.getByLabelText('Notiz des Betreibers')).toHaveValue('Pilot tenant');
  });

  it('that saving should result into the changes and the saved tenant in the form', async () => {
    // given
    const { andyAdmin } = await renderDetail();
    const saved = {
      ...TENANT,
      data: { ...TENANT.data, name: 'Family', note: undefined },
      audit: { ...TENANT.audit, version: 3 },
    };
    andyAdmin.PUT.mockReturnValueOnce(respond(saved));

    // when
    await userEvent.clear(screen.getByLabelText('Name'));
    await userEvent.type(screen.getByLabelText('Name'), 'Family');
    await userEvent.clear(screen.getByLabelText('Notiz des Betreibers'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyAdmin.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: TENANT_ID } },
      body: { name: 'Family', maxFileSizeBytes: 10485760, ollamaAllowed: false, version: 2 },
    });
    expect(await screen.findByRole('heading', { name: 'Family' })).toBeInTheDocument();
  });

  it('that saving with a note should result into the note sent', async () => {
    // given
    const { andyAdmin } = await renderDetail();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyAdmin.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: TENANT_ID } },
      body: {
        name: 'Family Example',
        maxFileSizeBytes: 10485760,
        ollamaAllowed: false,
        note: 'Pilot tenant',
        version: 2,
      },
    });
  });

  it('that allowing ollama should result into the permission sent', async () => {
    // given
    const { andyAdmin } = await renderDetail();

    // when
    await userEvent.click(screen.getByLabelText('Ollama erlauben'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyAdmin.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: TENANT_ID } },
      body: {
        name: 'Family Example',
        maxFileSizeBytes: 10485760,
        ollamaAllowed: true,
        note: 'Pilot tenant',
        version: 2,
      },
    });
  });

  it('that a conflict should result into the message and a reload of the tenant', async () => {
    // given
    const { andyAdmin } = await renderDetail();
    andyAdmin.PUT.mockReturnValueOnce(respond(null, 409));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    expect(await screen.findByText(/inzwischen geändert/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getAllByRole('button', { name: 'Neu laden' })[1] as HTMLElement);

    // then
    await waitFor(() => {
      expect(screen.queryByText(/inzwischen geändert/)).not.toBeInTheDocument();
    });
    expect(andyAdmin.GET).toHaveBeenCalledTimes(2);
  });

  it('that an action should result into the changed tenant', async () => {
    // given
    const { andyAdmin } = await renderDetail();
    andyAdmin.POST.mockReturnValueOnce(respond(withStatus('LOCKED')));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Sperren' }));

    // then
    expect(await screen.findByText('Gesperrt')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Entsperren' })).toBeInTheDocument();
  });

  it('that a confirmed deletion request should result into the deletion period, a cancelled one into nothing', async () => {
    // given
    const { andyAdmin } = await renderDetail();
    const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true);
    andyAdmin.POST.mockReturnValueOnce(respond(withStatus('DELETION_REQUESTED', '2027-01-06T10:00:00Z')));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Löschung beantragen' }));
    const callsAfterCancel = andyAdmin.POST.mock.calls.length;
    await userEvent.click(screen.getByRole('button', { name: 'Löschung beantragen' }));

    // then
    expect(confirm).toHaveBeenCalledWith(expect.stringContaining('Family Example'));
    expect(callsAfterCancel).toBe(0);
    expect(await screen.findByText('Löschung ab')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Sofort löschen' })).toBeInTheDocument();
  });

  it('that a failed action should result into its message and a reload of the tenant', async () => {
    // given
    const { andyAdmin } = await renderDetail();
    andyAdmin.POST.mockReturnValueOnce(respond(null, 409));
    await userEvent.click(screen.getByRole('button', { name: 'Sperren' }));
    expect(await screen.findByText(/passt nicht mehr zum Status/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

    // then
    await waitFor(() => {
      expect(screen.queryByText(/passt nicht mehr zum Status/)).not.toBeInTheDocument();
    });
    expect(andyAdmin.GET).toHaveBeenCalledTimes(2);
  });

  it('that a deleted tenant should result into no actions, no form and the note as text', async () => {
    // when
    await renderDetail(fakeAndyAdminClient(undefined, withStatus('DELETED')));

    // then
    expect(screen.getByText('Pilot tenant')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Speichern' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Sperren' })).not.toBeInTheDocument();
  });

  it('that a tenant with ollama allowed should result into the permission shown', async () => {
    // given
    const tenant = { ...TENANT, data: { ...TENANT.data, ollamaAllowed: true } };

    // when
    await renderDetail(fakeAndyAdminClient(undefined, tenant));

    // then
    expect(screen.getByText('Ollama').nextElementSibling).toHaveTextContent('Ja');
    expect(screen.getByLabelText('Ollama erlauben')).toBeChecked();
  });

  it('that a deleted tenant without note should result into no note', async () => {
    // given
    const { name, maxFileSizeBytes, ollamaAllowed, ownerEmail } = TENANT.data;
    const tenant = {
      ...TENANT,
      data: { name, maxFileSizeBytes, ollamaAllowed, ownerEmail, status: 'DELETED' as const },
    };

    // when
    await renderDetail(fakeAndyAdminClient(undefined, tenant));

    // then
    expect(screen.queryByText('Pilot tenant')).not.toBeInTheDocument();
  });

  it('that an unknown tenant should result into a hint', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockReturnValueOnce(respond(null, 404));

    // when
    await renderApp(PATH, { rootStore: fakeRootStore(andyAdmin).rootStore });

    // then
    expect(await screen.findByText('Diesen Mandanten gibt es nicht.')).toBeInTheDocument();
  });

  it('that a failed load should result into a retry that loads again', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockReturnValueOnce(respond(null, 500));
    await renderApp(PATH, { rootStore: fakeRootStore(andyAdmin).rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { name: 'Family Example' })).toBeInTheDocument();
  });
});
