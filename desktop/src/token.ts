import { randomBytes } from 'node:crypto';

const TOKEN_BYTES = 32;

/** The token of one start of the application: the services accept requests only with it, so no other program can use them. */
export function createToken(random: (size: number) => Buffer = randomBytes): string {
  return random(TOKEN_BYTES).toString('base64url');
}
