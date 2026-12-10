import '@fontsource-variable/inter';
import '@fontsource-variable/space-grotesk';
import './styles/main.scss';

import { configure } from 'mobx';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { AuthContext, AuthProvider } from 'react-oidc-context';

import {
  AuthGate,
  createLocalAuth,
  createLocalTokenSource,
  createUserManager,
  isLocalMode,
  onSigninCallback,
} from './auth';
import { initI18n } from './i18n';
import { createTenantStore } from './stores';
import { TenantApp, TenantGate } from './tenants';

const ROOT_ELEMENT_ID = 'root';

configure({ enforceActions: 'always' });

const root = document.getElementById(ROOT_ELEMENT_ID);
if (root === null) {
  throw new Error(`Element #${ROOT_ELEMENT_ID} not found`);
}

void initI18n().then(() => {
  if (isLocalMode()) {
    // The local edition has no sign-in: one user, the token comes with the address of the page.
    const tokenSource = createLocalTokenSource();
    const tenantStore = createTenantStore(tokenSource);
    createRoot(root).render(
      <StrictMode>
        <AuthContext.Provider value={createLocalAuth()}>
          <TenantGate tenantStore={tenantStore}>
            {(tenantId) => <TenantApp tokenSource={tokenSource} tenantStore={tenantStore} tenantId={tenantId} />}
          </TenantGate>
        </AuthContext.Provider>
      </StrictMode>,
    );
    return;
  }
  const userManager = createUserManager();
  const tenantStore = createTenantStore(userManager);
  createRoot(root).render(
    <StrictMode>
      <AuthProvider userManager={userManager} onSigninCallback={onSigninCallback}>
        <AuthGate>
          <TenantGate tenantStore={tenantStore}>
            {(tenantId) => <TenantApp tokenSource={userManager} tenantStore={tenantStore} tenantId={tenantId} />}
          </TenantGate>
        </AuthGate>
      </AuthProvider>
    </StrictMode>,
  );
});
