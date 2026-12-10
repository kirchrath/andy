import { render, screen } from '@testing-library/react';
import { AuthContext } from 'react-oidc-context';
import { describe, expect, it, vi } from 'vitest';

import { initI18n } from '../i18n';
import { TenantStore } from '../stores';
import { fakeAndyClient, fakeAuth, fakeRootStore } from '../test';
import { TenantApp } from './TenantApp';

const { createRootStore } = vi.hoisted(() => ({ createRootStore: vi.fn() }));

vi.mock('../stores', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../stores')>()),
  createRootStore,
}));

describe('TenantApp', () => {
  it('that rendering twice should result into one root store of the tenant', async () => {
    // given
    await initI18n();
    window.history.replaceState({}, '', '/t/tenant-1/calendar');
    createRootStore.mockImplementation(() => fakeRootStore().rootStore);
    const tokenSource = { getUser: () => Promise.resolve(null) };
    const tenantStore = new TenantStore(fakeAndyClient().client);
    const app = (
      <AuthContext value={fakeAuth()}>
        <TenantApp tokenSource={tokenSource} tenantStore={tenantStore} tenantId="tenant-1" />
      </AuthContext>
    );

    // when
    const { rerender } = render(app);
    rerender(app);

    // then
    expect(await screen.findByRole('heading', { name: 'Termine' })).toBeInTheDocument();
    expect(createRootStore).toHaveBeenCalledTimes(1);
    expect(createRootStore).toHaveBeenCalledWith(tokenSource, tenantStore, 'tenant-1');
  });
});
