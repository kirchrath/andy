import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { fakeAndyAdminClient, fakeRootStore, renderApp, respond, TENANT_ID } from '../test';

async function fillRequired() {
  await userEvent.type(screen.getByLabelText('Name'), '  Family Example ');
  await userEvent.type(screen.getByLabelText('E-Mail des ersten Owners'), 'owner@example.test');
}

describe('TenantCreatePage', () => {
  it('that the required fields only should result into a tenant with the default size and the detail page', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const { router } = await renderApp('/tenants/new', { rootStore: fakeRootStore(andyAdmin).rootStore });
    expect(screen.getByText('Leer lassen für den Standard von andy-admin.')).toBeInTheDocument();

    // when
    await fillRequired();
    await userEvent.click(screen.getByRole('button', { name: 'Mandant anlegen' }));

    // then
    expect(andyAdmin.POST).toHaveBeenCalledWith('/tenants', {
      body: { name: 'Family Example', ownerEmail: 'owner@example.test' },
    });
    expect(router.state.location.pathname).toBe(`/tenants/${TENANT_ID}`);
  });

  it('that all fields should result into a tenant with size and note', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    await renderApp('/tenants/new', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // when
    await fillRequired();
    await userEvent.type(screen.getByLabelText('Größengrenze je Datei (Bytes)'), '2097152');
    await userEvent.type(screen.getByLabelText('Notiz des Betreibers'), ' Pilot ');
    await userEvent.click(screen.getByRole('button', { name: 'Mandant anlegen' }));

    // then
    expect(screen.queryByText('2 MiB')).not.toBeInTheDocument();
    expect(andyAdmin.POST).toHaveBeenCalledWith('/tenants', {
      body: { name: 'Family Example', ownerEmail: 'owner@example.test', maxFileSizeBytes: 2097152, note: 'Pilot' },
    });
  });

  it('that allowing ollama should result into a tenant with the permission', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    await renderApp('/tenants/new', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // when
    await fillRequired();
    await userEvent.click(screen.getByLabelText('Ollama erlauben'));
    await userEvent.click(screen.getByRole('button', { name: 'Mandant anlegen' }));

    // then
    expect(andyAdmin.POST).toHaveBeenCalledWith('/tenants', {
      body: { name: 'Family Example', ownerEmail: 'owner@example.test', ollamaAllowed: true },
    });
  });

  it('that a size should result into the size in binary units below the field', async () => {
    // given
    await renderApp('/tenants/new');

    // when
    await userEvent.type(screen.getByLabelText('Größengrenze je Datei (Bytes)'), '2097152');

    // then
    expect(screen.getByText('2 MiB')).toBeInTheDocument();
  });

  it('that a rejected tenant should result into the error and staying on the form', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.POST.mockReturnValueOnce(respond(null, 400));
    const { router } = await renderApp('/tenants/new', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // when
    await fillRequired();
    await userEvent.click(screen.getByRole('button', { name: 'Mandant anlegen' }));

    // then
    expect(await screen.findByText('Die Angaben sind ungültig.')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/tenants/new');
  });

  it('that cancelling should result into the list', async () => {
    // given
    const { router } = await renderApp('/tenants/new');

    // when
    await userEvent.click(screen.getByRole('link', { name: 'Abbrechen' }));

    // then
    expect(router.state.location.pathname).toBe('/');
  });
});
