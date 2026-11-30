import type { AuthContextProps } from 'react-oidc-context';

import type { TokenSource } from '../api';

const LOCAL_MODE = 'local';
const TOKEN_KEY = 'andy.localToken';
const TOKEN_PARAMETER = 'token';

/** The local edition has no sign-in: the shell opens the page with the token of this start in the address (`#token=…`). */
export function isLocalMode(env: ImportMetaEnv = import.meta.env): boolean {
  return env.VITE_AUTH_MODE === LOCAL_MODE;
}

interface LocalWindow {
  location: Pick<Location, 'hash' | 'pathname' | 'search'>;
  history: Pick<History, 'replaceState'>;
  sessionStorage: Pick<Storage, 'getItem' | 'setItem'>;
}

/**
 * Takes the token from the address (and removes it from there, so it is not copied or bookmarked) and keeps it for the tab; a
 * reload then still has it.
 */
export function createLocalTokenSource(win: LocalWindow = window): TokenSource {
  const fromAddress = new URLSearchParams(win.location.hash.replace(/^#/, '')).get(TOKEN_PARAMETER);
  if (fromAddress) {
    win.sessionStorage.setItem(TOKEN_KEY, fromAddress);
    win.history.replaceState({}, document.title, `${win.location.pathname}${win.location.search}`);
  }
  return {
    getUser: () => {
      const token = win.sessionStorage.getItem(TOKEN_KEY);
      return Promise.resolve(token ? { access_token: token } : null);
    },
  };
}

/** The state of someone who is always signed in: the one user of the local edition. */
export function createLocalAuth(): AuthContextProps {
  return {
    isLoading: false,
    isAuthenticated: true,
    user: { profile: { sub: 'local' } },
    activeNavigator: undefined,
    error: undefined,
    signinRedirect: () => Promise.resolve(),
    signoutRedirect: () => Promise.resolve(),
  } as unknown as AuthContextProps;
}
