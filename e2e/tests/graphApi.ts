import { type Page } from '@playwright/test';

import { readFileSync } from 'node:fs';

import { BASE_URL, CLIENT_ID, REALM, TENANT_FILE } from '../environment/settings.ts';

const OIDC_USER_KEY = `oidc.user:${BASE_URL}/auth/realms/${REALM}:${CLIENT_ID}`;

export interface GraphNode {
  id: string;
  kind: string;
  label: string;
  area: string;
}

export interface GraphEdge {
  source: string;
  target: string;
  kind: string;
}

export interface Graph {
  nodes: GraphNode[];
  edges: GraphEdge[];
}

/** Reads the graph of the test tenant with the token of the signed in user, without leaving the page. */
export async function readGraph(page: Page, query = ''): Promise<Graph> {
  return page.evaluate(
    async ({ key, path }) => {
      const user = JSON.parse(sessionStorage.getItem(key) ?? '{}') as { access_token?: string };
      const response = await fetch(path, { headers: { Authorization: `Bearer ${user.access_token ?? ''}` } });
      return (await response.json()) as Graph;
    },
    {
      key: OIDC_USER_KEY,
      path: `/api/andy/t/${readFileSync(TENANT_FILE, 'utf8')}/graph?all=true&limit=100000${query}`,
    },
  );
}
