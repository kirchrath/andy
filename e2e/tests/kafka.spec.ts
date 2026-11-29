import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

import { expect, test } from '@playwright/test';

import { openNavigation, signIn } from './signIn.ts';

const E2E_DIR = fileURLToPath(new URL('..', import.meta.url));
const DEAD_LETTER_TOPIC = 'e2e_partner_dlt';

/** Writes a message into the dead letter topic of the foreign cluster (the second Kafka of the test environment). */
function writeDeadLetter(value: string): void {
  execFileSync(
    'docker',
    [
      'compose',
      'exec',
      '-T',
      'foreign-kafka',
      '/bin/bash',
      '-c',
      `echo '${value}' | /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server foreign-kafka:9092 --topic ${DEAD_LETTER_TOPIC}`,
    ],
    { cwd: E2E_DIR, stdio: 'ignore' },
  );
}

// The cluster and its switch are shared by the whole environment, so these tests run in one project only.
test.describe('Kafka sources', () => {
  test('that a message in the dead letter topic of a foreign cluster should result into an alert', async ({
    page,
    isMobile,
  }, testInfo) => {
    test.skip(testInfo.project.name !== 'desktop', 'The foreign cluster is shared by both projects');
    // given
    const marker = `[e2e-kafka-${String(Date.now())}]`;
    await signIn(page);
    await openNavigation(page, isMobile);
    await page.getByRole('link', { name: 'Warnungen' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Warnungen' })).toBeVisible();

    // when
    writeDeadLetter(`{"order":"${marker}"}`);

    // then
    // andy-kafka reads the topic, andy-alert shows the alert through its push signal; the list is never polled.
    // The list shows the topic as title and the newest alert first; the message is on the details page.
    const alert = page.getByRole('listitem').filter({ hasText: DEAD_LETTER_TOPIC }).first();
    await expect(alert).toBeVisible({ timeout: 30_000 });
    await expect(alert.getByText('partner ·')).toBeVisible();

    // when
    await alert.getByRole('link').click();

    // then
    await expect(page.getByRole('heading', { level: 1, name: DEAD_LETTER_TOPIC })).toBeVisible();
    await expect(page.getByText(marker)).toBeVisible();
    await expect(page.getByText('Aus einem Kafka-Topic angelegt')).toBeVisible();
    await expect(page.getByText('Cluster: partner')).toBeVisible();
    await expect(page.getByText(`Topic: ${DEAD_LETTER_TOPIC}`)).toBeVisible();
  });

  test('that a switched off cluster should result into its messages after it is switched on again', async ({
    page,
    isMobile,
  }, testInfo) => {
    test.skip(testInfo.project.name !== 'desktop', 'The foreign cluster is shared by both projects');
    // given
    const marker = `[e2e-kafka-off-${String(Date.now())}]`;
    // An alert that exists before the cluster is switched off, so the count below does not depend on other tests.
    writeDeadLetter(`{"order":"${marker}-warm-up"}`);
    await signIn(page);
    await openNavigation(page, isMobile);
    await page.getByRole('link', { name: 'Warnungen' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Warnungen' })).toBeVisible();
    const alerts = page.getByRole('listitem').filter({ hasText: DEAD_LETTER_TOPIC });
    // The environment is new for every run, so the list holds only a few alerts and one page is enough to count them.
    await expect(alerts.first()).toBeVisible({ timeout: 30_000 });
    const before = await alerts.count();
    await openNavigation(page, isMobile);
    await page.getByRole('link', { name: 'Kafka-Quellen' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Kafka-Quellen' })).toBeVisible();
    const cluster = page.getByRole('listitem').filter({ hasText: 'partner' });
    await expect(cluster.getByText('In Ordnung')).toBeVisible();

    // when
    await cluster.getByRole('switch', { name: 'partner lesen' }).click();

    // then
    await expect(cluster.getByRole('switch', { name: 'partner lesen' })).toHaveAttribute('aria-checked', 'false');

    // when
    writeDeadLetter(`{"order":"${marker}"}`);
    // andy-kafka polls every second in the test environment; nothing is read while the cluster is off.
    await page.waitForTimeout(5000);
    await cluster.getByRole('switch', { name: 'partner lesen' }).click();

    // then
    await expect(cluster.getByRole('switch', { name: 'partner lesen' })).toHaveAttribute('aria-checked', 'true');
    await openNavigation(page, isMobile);
    await page.getByRole('link', { name: 'Warnungen' }).click();
    await expect(alerts).toHaveCount(before + 1, { timeout: 30_000 });
    await alerts.first().getByRole('link').click();
    await expect(page.getByText(marker)).toBeVisible();
  });
});
