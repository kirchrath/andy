import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import i18n from 'i18next';
import { describe, expect, it, vi } from 'vitest';

import { fakeAuth, fakeUser, renderApp } from '../test';

describe('AppLayout', () => {
  it('that a signed in operator should result into the e-mail and a sign out', async () => {
    // given
    const signoutRedirect = vi.fn(() => Promise.resolve());
    await renderApp('/', { auth: fakeAuth({ user: fakeUser({ email: 'operator@example.test' }), signoutRedirect }) });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Abmelden' }));

    // then
    expect(screen.getByText('operator@example.test')).toBeInTheDocument();
    expect(signoutRedirect).toHaveBeenCalledOnce();
  });

  it('that a user without e-mail should result into the user name, without both into nothing', async () => {
    // given
    await renderApp('/', { auth: fakeAuth({ user: fakeUser({ preferred_username: 'operator' }) }) });
    expect(screen.getByText('operator')).toBeInTheDocument();

    // when
    await renderApp('/', { auth: fakeAuth({ user: null }) });

    // then
    expect(screen.getAllByRole('link', { name: 'Andy Admin' })).toHaveLength(2);
  });

  it('that switching the language should result into English texts', async () => {
    // given
    await renderApp('/');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Englisch' }));

    // then
    expect(i18n.language).toBe('en');
    expect(await screen.findByRole('heading', { name: 'Tenants' })).toBeInTheDocument();
  });

  it('that an unknown path should result into the list of tenants', async () => {
    // when
    const { router } = await renderApp('/unknown');

    // then
    expect(router.state.location.pathname).toBe('/');
  });
});
