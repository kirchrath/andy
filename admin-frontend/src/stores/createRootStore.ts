import { createAndyAdminClient, type TokenSource } from '../api';
import { RootStore } from './RootStore';

export function createRootStore(tokenSource: TokenSource, env: ImportMetaEnv = import.meta.env): RootStore {
  return new RootStore({ andyAdminClient: createAndyAdminClient(env.VITE_ANDY_ADMIN_URL, tokenSource) });
}
