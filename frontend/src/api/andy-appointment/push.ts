import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { AppointmentChangedDto } from './types';

/** Topic of the push messages of andy-appointment (see andy-appointment/README.md). */
export const APPOINTMENTS_TOPIC = '/topic/appointments';

export type AndyAppointmentPushConnector = PushConnector<AppointmentChangedDto>;

export function createAndyAppointmentPushConnector(
  baseUrl: string,
  tokenSource: TokenSource,
): AndyAppointmentPushConnector {
  return createPushConnector<AppointmentChangedDto>(baseUrl, APPOINTMENTS_TOPIC, tokenSource);
}
