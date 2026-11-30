import { describe, expect, it } from 'vitest';

import { andyLocalCommand } from '../src/command.ts';
import { resolvePaths } from '../src/paths.ts';

describe('resolvePaths', () => {
  it('that the build results of the repository should be used and Java from ANDY_JAVA, JAVA_HOME or the path', () => {
    // when
    const explicit = resolvePaths({ ANDY_JAVA: '/opt/java', JAVA_HOME: '/home/jdk' }, '/repo/desktop');
    const fromHome = resolvePaths({ JAVA_HOME: '/home/jdk' }, '/repo/desktop');
    const fromPath = resolvePaths({}, '/repo/desktop');

    // then
    expect(explicit.jar).toBe('/repo/andy-local/target/andy-local-0.0.1-SNAPSHOT.jar');
    expect(explicit.servicesDirectory).toBe('/repo/andy-local/target/services');
    expect(explicit.frontendDirectory).toBe('/repo/frontend/dist');
    expect(explicit.java).toBe('/opt/java');
    expect(fromHome.java).toBe('/home/jdk/bin/java');
    expect(fromPath.java).toBe('java');
  });
});

describe('andyLocalCommand', () => {
  it('that the command should start the jar with data, services, frontend, token and port', () => {
    // when
    const { command, args } = andyLocalCommand({
      paths: { java: 'java', jar: '/a.jar', servicesDirectory: '/s', frontendDirectory: '/f' },
      dataDirectory: '/d',
      token: 't',
      port: 7123,
    });

    // then
    expect(command).toBe('java');
    expect(args).toEqual(['-jar', '/a.jar', '--data=/d', '--services=/s', '--frontend=/f', '--token=t', '--port=7123']);
  });
});
