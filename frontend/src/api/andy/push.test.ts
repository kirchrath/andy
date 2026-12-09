import { describe, expect, it, vi } from 'vitest';

import { createAndyPushConnector, tenantTopic, userTopic } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('push of andy', () => {
  it('that the topic of a tenant should result into the path below the tenant', () => {
    // when
    const topic = tenantTopic('tenant-1', 'tasks');

    // then
    expect(topic).toBe('/topic/tenants/tenant-1/tasks');
  });

  it('that the queue of the user should result into the path below the tenant', () => {
    // when
    const queue = userTopic('tenant-1', 'notifications');

    // then
    expect(queue).toBe('/user/queue/tenants/tenant-1/notifications');
  });

  it('that creating the connector should result into a connector for the given topic', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyPushConnector('http://localhost:7091', '/topic/x', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7091', '/topic/x', tokenSource);
  });
});
