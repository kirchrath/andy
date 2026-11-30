import { expect, test } from '@playwright/test';

import { readGraph } from './graphApi.ts';
import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that a task with tags should result into a graph with its tag and day and a page that shows the graph', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-graph-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);

  // when
  await submitInput(page, `Plan the trip ${marker}`);

  // then
  // The stub sends the tags "E2E-KI" and "errands"; andy-graph builds the graph from the event of andy-task.
  await expect
    .poll(async () => (await readGraph(page)).nodes.some((node) => node.label.includes(marker)), { timeout: 60_000 })
    .toBe(true);
  const graph = await readGraph(page);
  const task = graph.nodes.find((node) => node.label.includes(marker));
  expect(task?.kind).toBe('TASK');
  const tagNodes = graph.edges
    .filter((edge) => edge.source === task?.id && edge.kind === 'HAS_TAG')
    .map((edge) => graph.nodes.find((node) => node.id === edge.target)?.label);
  expect(tagNodes.sort()).toEqual(['e2e-ki', 'errands']);

  // when
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Graph' }).click();

  // then
  await expect(page.getByRole('heading', { level: 1, name: 'Graph' })).toBeVisible();
  await expect(page.getByText(/\d+ Knoten, \d+ Kanten/)).toBeVisible();
  await expect(page.getByRole('img', { name: 'Graph' })).toBeVisible();

  // when
  await page.getByRole('combobox', { name: 'Tag', exact: true }).selectOption('errands');

  // then
  await expect(page.getByText(/\d+ Knoten, \d+ Kanten/)).toBeVisible();
  const filtered = await readGraph(page, '&tag=errands');
  expect(filtered.nodes.some((node) => node.label.includes(marker))).toBe(true);
});
