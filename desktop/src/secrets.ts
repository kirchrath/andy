export interface SecretEntry {
  service: string;
  name: string;
  value: string;
}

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
 * The secrets of the services (API keys, passwords): kept in one file, encrypted with the key chain of the operating system.
 * The services keep them only in memory; the shell hands them over again after every start.
 */
export class SecretVault {
  private readonly file: string;
  private readonly cipher: Cipher;
  private readonly files: Files;

  constructor(file: string, cipher: Cipher, files: Files) {
    this.file = file;
    this.cipher = cipher;
    this.files = files;
  }

  async save(service: string, name: string, value: string): Promise<void> {
    const kept = (await this.all()).filter((entry) => entry.service !== service || entry.name !== name);
    await this.files.write(this.file, await this.cipher.encrypt(JSON.stringify([...kept, { service, name, value }])));
  }

  /** A file that cannot be decrypted any more (e.g. the key of the key chain is another one) counts as empty: the secrets are entered again. */
  async all(): Promise<SecretEntry[]> {
    const content = await this.files.read(this.file);
    if (content === undefined) {
      return [];
    }
    try {
      return JSON.parse(await this.cipher.decrypt(content)) as SecretEntry[];
    } catch {
      return [];
    }
  }
}
