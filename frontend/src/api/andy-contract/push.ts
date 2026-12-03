import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { ContractChangedDto } from './types';

/** Topic of the push messages of andy-contract (see andy-contract/README.md). */
export const CONTRACTS_TOPIC = '/topic/contracts';

export type AndyContractPushConnector = PushConnector<ContractChangedDto>;

export function createAndyContractPushConnector(baseUrl: string, tokenSource: TokenSource): AndyContractPushConnector {
  return createPushConnector<ContractChangedDto>(baseUrl, CONTRACTS_TOPIC, tokenSource);
}
