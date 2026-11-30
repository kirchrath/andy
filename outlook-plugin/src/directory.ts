/** The parts of the File System Access API that are used; the DOM library of TypeScript does not know the picker. */
export interface WritableFile {
  write(data: string): Promise<void>;
  close(): Promise<void>;
}

export interface DirectoryHandle {
  getFileHandle(name: string, options: { create: boolean }): Promise<{ createWritable(): Promise<WritableFile> }>;
  queryPermission(descriptor: { mode: 'readwrite' }): Promise<PermissionState>;
  requestPermission(descriptor: { mode: 'readwrite' }): Promise<PermissionState>;
}

/** Remembers the chosen directory between visits. */
export interface HandleStore {
  load(): Promise<DirectoryHandle | undefined>;
  save(handle: DirectoryHandle): Promise<void>;
}

export type DirectoryPicker = () => Promise<DirectoryHandle>;

/**
 * The directory to write to: the remembered one, or one the user chooses now (only once; the browser keeps the
 * permission for the visit and asks again after a restart, which needs the click on the button). Undefined if the user
 * does not allow writing.
 */
export async function writableDirectory(
  store: HandleStore,
  pick: DirectoryPicker,
): Promise<DirectoryHandle | undefined> {
  let handle = await store.load();
  if (!handle) {
    handle = await pick();
    await store.save(handle);
  }
  if ((await handle.queryPermission({ mode: 'readwrite' })) === 'granted') {
    return handle;
  }
  return (await handle.requestPermission({ mode: 'readwrite' })) === 'granted' ? handle : undefined;
}

/**
 * Writes the file. The browser writes to a temporary file (.crswap) first and replaces the target when the file is
 * closed, so Andy never reads a half-written file (Andy also waits until a file is not changed any more).
 */
export async function writeFile(directory: DirectoryHandle, name: string, content: string): Promise<void> {
  const file = await directory.getFileHandle(name, { create: true });
  const writable = await file.createWritable();
  await writable.write(content);
  await writable.close();
}

/** Whether the remembered directory can be written to without asking (the pickup has no click to ask with). */
export async function hasPermission(store: HandleStore): Promise<boolean> {
  const handle = await store.load();
  return handle !== undefined && (await handle.queryPermission({ mode: 'readwrite' })) === 'granted';
}
