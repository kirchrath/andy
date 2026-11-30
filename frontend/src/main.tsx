import '@fontsource-variable/inter';
import '@fontsource-variable/space-grotesk';
import './styles/main.scss';

import { configure } from 'mobx';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { AuthContext, AuthProvider } from 'react-oidc-context';

import { App } from './App';
import {
  AuthGate,
  createLocalAuth,
  createLocalTokenSource,
  createUserManager,
  isLocalMode,
  onSigninCallback,
} from './auth';
import { initI18n } from './i18n';
import { createRootStore } from './stores';

const ROOT_ELEMENT_ID = 'root';

configure({ enforceActions: 'always' });

const root = document.getElementById(ROOT_ELEMENT_ID);
if (root === null) {
  throw new Error(`Element #${ROOT_ELEMENT_ID} not found`);
}

void initI18n().then(() => {
  if (isLocalMode()) {
    // The local edition has no sign-in: one user, the token comes with the address of the page.
    const rootStore = createRootStore(createLocalTokenSource());
    createRoot(root).render(
      <StrictMode>
        <AuthContext.Provider value={createLocalAuth()}>
          <App rootStore={rootStore} />
        </AuthContext.Provider>
      </StrictMode>,
    );
    return;
  }
  const userManager = createUserManager();
  const rootStore = createRootStore(userManager);
  createRoot(root).render(
    <StrictMode>
      <AuthProvider userManager={userManager} onSigninCallback={onSigninCallback}>
        <AuthGate>
          <App rootStore={rootStore} />
        </AuthGate>
      </AuthProvider>
    </StrictMode>,
  );
});
