import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { fakeAndyAdminClient, fakeRootStore, renderApp, respond, TENANT_ID, TENANT_ITEM } from '../test';

describe('TenantListPage', () => {
  it('that the tenants should result into a table with name, owner, status and end of the deletion period', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient({
      items: [
        TENANT_ITEM,
        {
          ...TENANT_ITEM,
          id: 'other',
          name: 'Club',
          status: 'DELETION_REQUESTED',
          deleteAfter: '2027-01-06T10:00:00Z',
        },
      ],
      totalPages: 1,
      totalCount: 2,
    });

    // when
    await renderApp('/', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // then
    expect(await screen.findByRole('link', { name: 'Family Example' })).toHaveAttribute(
      'href',
      `/tenants/${TENANT_ID}`,
    );
    expect(screen.getByText('Löschung beantragt')).toBeInTheDocument();
    expect(screen.getAllByText('owner@example.test')).toHaveLength(2);
    expect(screen.getByText(/2027/)).toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: 'Seiten' })).not.toBeInTheDocument();
  });

  it('that no tenants should result into a hint', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient({ items: [], totalPages: 0, totalCount: 0 });

    // when
    await renderApp('/', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // then
    expect(await screen.findByText('Es gibt noch keine Mandanten.')).toBeInTheDocument();
  });

  it('that a failed load should result into a message and a retry that loads again', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockReturnValueOnce(respond(null, 500));
    await renderApp('/', { rootStore: fakeRootStore(andyAdmin).rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('link', { name: 'Family Example' })).toBeInTheDocument();
  });

  it('that several pages should result into paging forward and back', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient({ items: [TENANT_ITEM], totalPages: 2, totalCount: 21 });
    await renderApp('/', { rootStore: fakeRootStore(andyAdmin).rootStore });
    const back = await screen.findByRole('button', { name: 'Zurück' });
    expect(back).toBeDisabled();
    expect(screen.getByText('Seite 1 von 2 (21 Mandanten)')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
    await screen.findByText('Seite 2 von 2 (21 Mandanten)');
    await userEvent.click(screen.getByRole('button', { name: 'Zurück' }));

    // then
    await waitFor(() => {
      expect(screen.getByText('Seite 1 von 2 (21 Mandanten)')).toBeInTheDocument();
    });
    expect(andyAdmin.GET).toHaveBeenCalledWith('/tenants', { params: { query: { page: 1, size: 20 } } });
  });

  it('that creating should result into the form', async () => {
    // given
    const { router } = await renderApp('/');

    // when
    await userEvent.click(screen.getByRole('link', { name: 'Mandant anlegen' }));

    // then
    expect(router.state.location.pathname).toBe('/tenants/new');
  });
});
