import { describe, expect, it, vi } from 'vitest';

import { createLunaProjectPushConnector, PROJECTS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createLunaProjectPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of projects', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createLunaProjectPushConnector('http://localhost:7087', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7087', PROJECTS_TOPIC, tokenSource);
  });
});
