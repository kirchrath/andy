import { WebStorageStateStore, type User } from 'oidc-client-ts';
import { describe, expect, it, vi } from 'vitest';

import { createSignInState, createUserManager, onSigninCallback } from './oidcConfig';

const ENV = {
  VITE_OIDC_AUTHORITY: 'http://localhost:7080/auth/realms/andy',
  VITE_OIDC_CLIENT_ID: 'andy-frontend',
} as ImportMetaEnv;

describe('oidcConfig', () => {
  it('that creating the user manager should result into the authority, client and redirects of the app', () => {
    // given
    const origin = window.location.origin;

    // when
    const { settings } = createUserManager(ENV);

    // then
    expect(settings.authority).toBe('http://localhost:7080/auth/realms/andy');
    expect(settings.client_id).toBe('andy-frontend');
    expect(settings.redirect_uri).toBe(`${origin}/`);
    expect(settings.post_logout_redirect_uri).toBe(`${origin}/`);
    expect(settings.userStore).toBeInstanceOf(WebStorageStateStore);
    expect(settings.automaticSilentRenew).toBe(true);
  });

  it('that an authority given as path should result into an address on the origin of the app', () => {
    // given
    const env = { ...ENV, VITE_OIDC_AUTHORITY: '/auth/realms/andy' } as ImportMetaEnv;

    // when
    const { settings } = createUserManager(env);

    // then
    expect(settings.authority).toBe(`${window.location.origin}/auth/realms/andy`);
  });

  it('that creating the user manager without arguments should result into the vite environment', () => {
    // given
    vi.stubEnv('VITE_OIDC_AUTHORITY', 'http://localhost:7080/auth/realms/andy');
    const env = import.meta.env;

    // when
    const { settings } = createUserManager();
    vi.unstubAllEnvs();

    // then
    expect(settings.client_id).toBe(env.VITE_OIDC_CLIENT_ID);
  });

  it('that returning from keycloak without requested page should result into an address without code and state', () => {
    // given
    window.history.replaceState({}, '', '/tasks?code=abc&state=xyz');

    // when
    onSigninCallback(undefined);

    // then
    expect(window.location.pathname).toBe('/tasks');
    expect(window.location.search).toBe('');
  });

  it('that returning from keycloak should result into the page requested before signing in', () => {
    // given
    window.history.replaceState({}, '', '/calendar');
    const state = createSignInState();
    window.history.replaceState({}, '', '/?code=abc&state=xyz');

    // when
    onSigninCallback({ state } as unknown as User);

    // then
    expect(window.location.pathname).toBe('/calendar');
    expect(window.location.search).toBe('');
  });

  it('that a return target outside the app should result into the current page', () => {
    // given
    window.history.replaceState({}, '', '/?code=abc&state=xyz');

    // when
    onSigninCallback({ state: { returnTo: '//evil.example/' } } as unknown as User);

    // then
    expect(window.location.pathname).toBe('/');
    expect(window.location.search).toBe('');
  });
});
