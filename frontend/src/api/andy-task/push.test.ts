import { describe, expect, it, vi } from 'vitest';

import { createAndyTaskPushConnector, TASKS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyTaskPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of tasks', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyTaskPushConnector('http://localhost:7082', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7082', TASKS_TOPIC, tokenSource);
  });
});
