import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { ShoppingItemChangedDto } from './types';

/** Topic of the push messages of andy-shopping (see andy-shopping/README.md). */
export const SHOPPING_ITEMS_TOPIC = '/topic/shopping-items';

export type AndyShoppingPushConnector = PushConnector<ShoppingItemChangedDto>;

export function createAndyShoppingPushConnector(baseUrl: string, tokenSource: TokenSource): AndyShoppingPushConnector {
  return createPushConnector<ShoppingItemChangedDto>(baseUrl, SHOPPING_ITEMS_TOPIC, tokenSource);
}
