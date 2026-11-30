import type { Paths } from './paths.ts';

export interface Command {
  command: string;
  args: string[];
}

export interface LaunchOptions {
  paths: Paths;
  dataDirectory: string;
  token: string;
  port: number;
}

/** The command line that starts andy-local (see its README for the arguments). */
export function andyLocalCommand({ paths, dataDirectory, token, port }: LaunchOptions): Command {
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
  };
}
