import { join } from 'node:path';

export interface Paths {
  jar: string;
  servicesDirectory: string;
  frontendDirectory: string;
  java: string;
}

const JAR = 'andy-local-0.0.1-SNAPSHOT.jar';

/**
 * Where the parts of the application are. In development they are the build results in the repository (the shell lives in
 * {@code <repository>/desktop}); {@code ANDY_JAVA} names the Java to use, otherwise {@code JAVA_HOME} or the one on the path.
 */
export function resolvePaths(environment: Record<string, string | undefined>, shellDirectory: string): Paths {
  const repository = join(shellDirectory, '..');
  const local = join(repository, 'andy-local', 'target');
  const home = environment['JAVA_HOME'];
  return {
    jar: join(local, JAR),
    servicesDirectory: join(local, 'services'),
    frontendDirectory: join(repository, 'frontend', 'dist'),
    java: environment['ANDY_JAVA'] ?? (home === undefined ? 'java' : join(home, 'bin', 'java')),
  };
}
