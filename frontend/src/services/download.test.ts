import { afterEach, describe, expect, it, vi } from 'vitest';

import { saveBlob } from './download';

describe('saveBlob', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('that saving a blob should result into a click on a download link with the file name and a released address', () => {
    // given
    const createObjectURL = vi.fn(() => 'blob:file');
    const revokeObjectURL = vi.fn();
    vi.stubGlobal('URL', { createObjectURL, revokeObjectURL });
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
    const blob = new Blob(['x']);

    // when
    saveBlob(blob, 'invoice.pdf');

    // then
    expect(createObjectURL).toHaveBeenCalledWith(blob);
    expect(click).toHaveBeenCalledOnce();
    expect(click.mock.instances[0]).toMatchObject({ download: 'invoice.pdf' });
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:file');
    vi.unstubAllGlobals();
  });
});
