/** Hands a file the app holds in memory to the user's browser as a download. */
export type BlobSaver = (blob: Blob, fileName: string) => void;

export const saveBlob: BlobSaver = (blob, fileName) => {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
};
