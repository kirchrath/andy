import type { Paths } from './paths.ts';

export interface Command {
  command: string;
  args: string[];
  /** Added to the environment of the process: the master key goes there, so it does not show in the process list. */
  env?: Record<string, string>;
}

export interface LaunchOptions {
  paths: Paths;
  dataDirectory: string;
  token: string;
  port: number;
  masterKey: string;
}

/** The command line that starts andy-local (see its README for the arguments). */
export function andyLocalCommand({ paths, dataDirectory, token, port, masterKey }: LaunchOptions): Command {
  return {
    command: paths.java,
    args: [
      '-jar',
      paths.jar,
      `--data=${dataDirectory}`,
      `--services=${paths.servicesDirectory}`,
      `--frontend=${paths.frontendDirectory}`,
      `--token=${token}`,
      `--port=${String(port)}`,
    ],
    env: { ANDY_MASTER_KEY: masterKey },
  };
}
