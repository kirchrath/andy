import { describe, expect, it, vi } from 'vitest';

import { createAndyAppointmentPushConnector, APPOINTMENTS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyAppointmentPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of appointments', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyAppointmentPushConnector('http://localhost:7085', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7085', APPOINTMENTS_TOPIC, tokenSource);
  });
});
