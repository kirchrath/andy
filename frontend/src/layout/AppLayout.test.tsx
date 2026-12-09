import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { fakeAuth, fakeRootStore, fakeUser, renderApp } from '../test';

describe('AppLayout', () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it('that a user with several tenants should be able to switch to another tenant', async () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });
    const { rootStore } = fakeRootStore();
    await rootStore.tenantStore.load();
    await renderApp('/', { rootStore });

    // when
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Mandant' }), 'Work');

    // then
    expect(assign).toHaveBeenCalledWith('/t/tenant-2/');
  });

  it('that a user with only one tenant should have no tenant switch', async () => {
    // when
    await renderApp('/');

    // then
    expect(screen.queryByRole('combobox', { name: 'Mandant' })).not.toBeInTheDocument();
  });

  it('that the settings should be in the navigation of the local edition only', async () => {
    // when
    await renderApp('/');

    // then
    expect(screen.queryByRole('link', { name: 'Einstellungen' })).not.toBeInTheDocument();
  });

  it('that the local edition should have no sign out', async () => {
    // given
    vi.stubEnv('VITE_AUTH_MODE', 'local');
    await renderApp('/');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Benutzermenü' }));

    // then
    expect(screen.queryByRole('menuitem', { name: 'Abmelden' })).not.toBeInTheDocument();
  });

  it('that the local edition should offer the settings in the navigation', async () => {
    // given
    vi.stubEnv('VITE_AUTH_MODE', 'local');

    // when
    await renderApp('/');

    // then
    expect(screen.getByRole('link', { name: 'Einstellungen' })).toBeInTheDocument();
  });

  it('that opening the start page should result into the quick input with all areas in the navigation', async () => {
    // given
    const path = '/';

    // when
    await renderApp(path);

    // then
    expect(screen.getByRole('heading', { name: 'Was steht an?' })).toBeInTheDocument();
    const navigation = screen.getByRole('navigation', { name: 'Hauptnavigation' });
    expect(within(navigation).getByRole('link', { name: 'Schnelleingabe' })).toHaveClass('active');
    for (const area of ['Aufgaben', 'Termine', 'Einkauf & Haushalt', 'Finanzen & Verträge', 'Monitoring']) {
      expect(within(navigation).getByRole('link', { name: area })).toBeInTheDocument();
    }
    expect(within(navigation).getAllByText('bald')).toHaveLength(3);
    expect(within(within(navigation).getByRole('link', { name: 'Aufgaben' })).queryByText('bald')).toBeNull();
  });

  it('that choosing an area should result into its placeholder page', async () => {
    // given
    const { router } = await renderApp('/');
    const navigation = screen.getByRole('navigation', { name: 'Hauptnavigation' });

    // when
    await userEvent.click(within(navigation).getByRole('link', { name: /Einkauf & Haushalt/ }));

    // then
    expect(router.state.location.pathname).toBe('/shopping');
    expect(screen.getByRole('heading', { name: 'Einkauf & Haushalt' })).toBeInTheDocument();
    expect(screen.getByText('Dieser Bereich kommt in einem späteren Schritt.')).toBeInTheDocument();
  });

  it('that collapsing the navigation should result into a remembered collapsed navigation', async () => {
    // given
    const { container } = await renderApp('/');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Einklappen' }));

    // then
    expect(container.querySelector('.app-shell')).toHaveClass('is-collapsed');
    expect(screen.getByRole('button', { name: 'Ausklappen' })).toHaveAttribute('aria-expanded', 'false');
    expect(readPreference(STORAGE_KEYS.navigationCollapsed)).toBe('true');
  });

  it('that a remembered collapsed navigation should result into a collapsed navigation on start', async () => {
    // given
    writePreference(STORAGE_KEYS.navigationCollapsed, 'true');

    // when
    const { container } = await renderApp('/');

    // then
    expect(container.querySelector('.app-shell')).toHaveClass('is-collapsed');
  });

  it('that switching to English should result into English texts', async () => {
    // given
    await renderApp('/');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Englisch' }));

    // then
    expect(await screen.findByRole('heading', { name: "What's on your mind?" })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'German' })).toHaveAttribute('aria-pressed', 'false');
    expect(readPreference(STORAGE_KEYS.language)).toBe('en');
  });

  it('that a signed in user should result into the first name in the user menu', async () => {
    // given
    const path = '/';

    // when
    await renderApp(path);

    // then
    expect(screen.getByRole('button', { name: 'Benutzermenü' })).toHaveTextContent('Testperson');
  });

  it('that a user without first name should result into the user name in the user menu', async () => {
    // given
    const auth = fakeAuth({ user: fakeUser({ preferred_username: 'testperson' }) });

    // when
    await renderApp('/', { auth });

    // then
    expect(screen.getByRole('button', { name: 'Benutzermenü' })).toHaveTextContent('testperson');
  });

  it('that a missing user should result into an empty name in the user menu', async () => {
    // given
    const auth = fakeAuth({ user: null });

    // when
    await renderApp('/', { auth });

    // then
    expect(screen.getByRole('button', { name: 'Benutzermenü' })).toHaveTextContent('');
  });

  it('that signing out should result into a sign out at keycloak', async () => {
    // given
    const signoutRedirect = vi.fn(() => Promise.resolve());
    await renderApp('/', { auth: fakeAuth({ signoutRedirect }) });
    await userEvent.click(screen.getByRole('button', { name: 'Benutzermenü' }));

    // when
    await userEvent.click(screen.getByRole('menuitem', { name: 'Abmelden' }));

    // then
    expect(signoutRedirect).toHaveBeenCalledTimes(1);
  });

  it('that choosing a life area should result into a remembered area and the quick input for it', async () => {
    // given
    await renderApp('/');
    const areas = screen.getByRole('group', { name: 'Angezeigter Lebensbereich' });

    // when
    await userEvent.click(within(areas).getByRole('button', { name: 'Beruflich' }));

    // then
    expect(within(areas).getByRole('button', { name: 'Beruflich' })).toHaveAttribute('aria-pressed', 'true');
    expect(within(areas).getByRole('button', { name: 'Alle Bereiche' })).toHaveAttribute('aria-pressed', 'false');
    expect(readPreference(STORAGE_KEYS.lifeAreaFilter)).toBe('WORK');
    expect(screen.queryByRole('group', { name: 'Lebensbereich' })).toBeNull();
  });

  it('that hiding an area on this device should result into no area switch and only the other area', async () => {
    // given
    await renderApp('/');
    await userEvent.click(screen.getByRole('button', { name: 'Benutzermenü' }));
    const areas = screen.getByRole('group', { name: 'Bereiche auf diesem Gerät' });

    // when
    await userEvent.click(within(areas).getByRole('checkbox', { name: 'Beruflich' }));

    // then
    expect(within(areas).getByRole('checkbox', { name: 'Beruflich' })).not.toBeChecked();
    expect(within(areas).getByRole('checkbox', { name: 'Privat' })).toBeDisabled();
    expect(screen.queryByRole('group', { name: 'Angezeigter Lebensbereich' })).toBeNull();
    expect(readPreference(STORAGE_KEYS.lifeAreaHidden)).toBe('WORK');
    expect(
      screen.getByText('Wird unter „Privat“ gespeichert – umstellen über den Lebensbereich oben.'),
    ).toBeInTheDocument();
  });

  it('that showing a hidden area again should result into the area switch with this area', async () => {
    // given
    writePreference(STORAGE_KEYS.lifeAreaHidden, 'WORK');
    await renderApp('/');
    await userEvent.click(screen.getByRole('button', { name: 'Benutzermenü' }));

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Beruflich' }));

    // then
    const switcher = screen.getByRole('group', { name: 'Angezeigter Lebensbereich' });
    expect(within(switcher).getByRole('button', { name: 'Beruflich' })).toBeInTheDocument();
  });
});
