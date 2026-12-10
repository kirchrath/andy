import { randomBytes } from 'node:crypto';

const KEY_BYTES = 32;

/** Encrypts with the key chain of the operating system (Electron's safeStorage). */
export interface Cipher {
  encrypt(plain: string): Promise<Buffer>;
  decrypt(encrypted: Buffer): Promise<string>;
}

export interface Files {
  read(file: string): Promise<Buffer | undefined>;
  write(file: string, content: Buffer): Promise<void>;
}

/**
 * The master key of andy (it wraps the data keys of the tenants): made at the first start and kept in one file, encrypted with the
 * key chain of the operating system. Without it the data of the tenants cannot be read, so the file belongs in every backup.
 */
export class MasterKey {
  private readonly file: string;
  private readonly cipher: Cipher;
  private readonly files: Files;
  private readonly random: (size: number) => Buffer;

  constructor(file: string, cipher: Cipher, files: Files, random: (size: number) => Buffer = randomBytes) {
    this.file = file;
    this.cipher = cipher;
    this.files = files;
    this.random = random;
  }

  /** The key as Base64 (what andy-local takes), made and kept if there is none yet. */
  async load(): Promise<string> {
    const content = await this.files.read(this.file);
    if (content !== undefined) {
      return this.cipher.decrypt(content);
    }
    const key = this.random(KEY_BYTES).toString('base64');
    await this.files.write(this.file, await this.cipher.encrypt(key));
    return key;
  }
}
