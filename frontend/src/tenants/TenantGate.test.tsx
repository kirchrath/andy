import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { TenantListItemDto } from '../api';
import { initI18n } from '../i18n';
import { STORAGE_KEYS } from '../services';
import { TenantStore } from '../stores';
import { fakeAndyClient, TENANTS } from '../test';
import { TenantGate } from './TenantGate';

function show(path: string): void {
  window.history.pushState({}, '', path);
}

async function renderGate(tenants: TenantListItemDto[] | null = TENANTS) {
  await initI18n();
  const andy = fakeAndyClient(tenants);
  const store = new TenantStore(andy.client);
  const redirect = vi.fn();
  render(
    <TenantGate tenantStore={store} redirect={redirect}>
      {(tenantId) => <p>App of {tenantId}</p>}
    </TenantGate>,
  );
  return { andy, store, redirect };
}

describe('TenantGate', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    show('/');
  });

  it('that a known tenant in the address should result into its app and be remembered', async () => {
    // given
    show('/t/tenant-2/tasks');
    const store = new TenantStore(fakeAndyClient().client);
    await initI18n();

    // when
    render(<TenantGate tenantStore={store}>{(tenantId) => <p>App of {tenantId}</p>}</TenantGate>);

    // then
    expect(await screen.findByText('App of tenant-2')).toBeInTheDocument();
    expect(window.localStorage.getItem(STORAGE_KEYS.lastTenant)).toBe('tenant-2');
  });

  it('that a path without tenant should result into the same path of the tenant used last', async () => {
    // given
    show('/tasks?status=OPEN#top');
    window.localStorage.setItem(STORAGE_KEYS.lastTenant, 'tenant-2');

    // when
    const { redirect } = await renderGate();

    // then
    await waitFor(() => {
      expect(redirect).toHaveBeenCalledWith('/t/tenant-2/tasks?status=OPEN#top');
    });
  });

  it('that a path without tenant and no remembered tenant should result into the first tenant', async () => {
    // given
    show('/');
    window.localStorage.setItem(STORAGE_KEYS.lastTenant, 'gone');

    // when
    const { redirect } = await renderGate();

    // then
    await waitFor(() => {
      expect(redirect).toHaveBeenCalledWith('/t/tenant-1/');
    });
  });

  it('that an unknown tenant in the address should result into the start page of another tenant', async () => {
    // given
    show('/t/3f2b8a52-6d0e-4d3c-9d3a-0b6a7f7a9c11/tasks');

    // when
    const { redirect } = await renderGate();

    // then
    await waitFor(() => {
      expect(redirect).toHaveBeenCalledWith('/t/tenant-1/');
    });
  });

  it('that a user without tenants should result into a message instead of the app', async () => {
    // when
    const { redirect } = await renderGate([]);

    // then
    expect(await screen.findByText('Du bist in keinem Mandanten Mitglied')).toBeInTheDocument();
    expect(redirect).not.toHaveBeenCalled();
  });

  it('that the tenants being loaded should result into a spinner', async () => {
    // when
    await renderGate();

    // then
    expect(screen.getByText('Mandanten werden geladen …')).toBeInTheDocument();
  });

  it('that failing to load the tenants should result into an error that can be retried', async () => {
    // given
    const { andy } = await renderGate(null);
    await screen.findByText('Mandanten konnten nicht geladen werden');
    andy.GET.mockClear();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(andy.GET).toHaveBeenCalledTimes(1);
  });

  it('that the default redirect should replace the location of the page', async () => {
    // given
    const replace = vi.fn();
    vi.stubGlobal('location', { pathname: '/', search: '', hash: '', replace });
    const store = new TenantStore(fakeAndyClient().client);
    await initI18n();

    // when
    render(<TenantGate tenantStore={store}>{() => null}</TenantGate>);

    // then
    await waitFor(() => {
      expect(replace).toHaveBeenCalledWith('/t/tenant-1/');
    });
    vi.unstubAllGlobals();
  });
});
