import { type Page } from '@playwright/test';

import { BASE_URL, CLIENT_ID, REALM } from '../environment/settings.ts';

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

/** Reads the graph of andy-graph with the token of the signed in user, without leaving the page. */
export async function readGraph(page: Page, query = ''): Promise<Graph> {
  return page.evaluate(
    async ({ key, path }) => {
      const user = JSON.parse(sessionStorage.getItem(key) ?? '{}') as { access_token?: string };
      const response = await fetch(path, { headers: { Authorization: `Bearer ${user.access_token ?? ''}` } });
      return (await response.json()) as Graph;
    },
    { key: OIDC_USER_KEY, path: `/api/andy-graph/graph?all=true&limit=100000${query}` },
  );
}
