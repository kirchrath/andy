export type LoadState = 'idle' | 'loading' | 'loaded' | 'notFound' | 'failed';
export type SaveError = 'conflict' | 'invalid' | 'failed';

const HTTP_BAD_REQUEST = 400;
const HTTP_CONFLICT = 409;

export function saveErrorOf(status: number): SaveError {
  if (status === HTTP_CONFLICT) {
    return 'conflict';
  }
  return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
}
