package de.kirchrath.andy.local;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/** Builds an executable jar (Spring Boot layout) with {@link FixtureService}, as the services are delivered. */
final class FixtureJar {

    private FixtureJar() {
    }

    static Path create(Path file, boolean withTomcat) throws IOException {
        var manifest = new Manifest();
        var attributes = manifest.getMainAttributes();
        attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.putValue("Main-Class", "org.springframework.boot.loader.launch.JarLauncher");
        attributes.putValue("Start-Class", FixtureService.class.getName());
        attributes.putValue("Spring-Boot-Classes", "BOOT-INF/classes/");
        attributes.putValue("Spring-Boot-Lib", "BOOT-INF/lib/");
        try (var jar = new JarOutputStream(Files.newOutputStream(file), manifest)) {
            for (var directory : new String[] {"BOOT-INF/", "BOOT-INF/classes/", "BOOT-INF/lib/"}) {
                jar.putNextEntry(new JarEntry(directory));
                jar.closeEntry();
            }
            // The repackager of Spring Boot leaves the files below META-INF/ at the root of the jar, outside of BOOT-INF/classes.
            jar.putNextEntry(new JarEntry("META-INF/spring/fixture.imports"));
            jar.write("root".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
            add(jar, FixtureService.class);
            if (withTomcat) {
                var entry = "org/apache/catalina/webresources/TomcatURLStreamHandlerFactory";
                jar.putNextEntry(new JarEntry("BOOT-INF/classes/" + entry + ".class"));
                jar.write(compileTomcatStub(file.getParent(), entry));
                jar.closeEntry();
            }
        }
        return file;
    }

    /**
     * Stands in for Tomcat in a test service, so that the launcher can switch it off. It is compiled here and only put into
     * the jar: on the class path of the tests it would replace the real class of Tomcat.
     */
    private static byte[] compileTomcatStub(Path directory, String entry) throws IOException {
        var source = directory.resolve("TomcatURLStreamHandlerFactory.java");
        Files.writeString(source, """
                package org.apache.catalina.webresources;

                public final class TomcatURLStreamHandlerFactory {
                    public static void disable() {
                    }
                }
                """);
        var compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
        var output = Files.createTempDirectory(directory, "stub");
        compiler.run(null, null, null, "-d", output.toString(), source.toString());
        return Files.readAllBytes(output.resolve(entry + ".class"));
    }

    private static void add(JarOutputStream jar, Class<?> type) throws IOException {
        var name = type.getName().replace('.', '/') + ".class";
        jar.putNextEntry(new JarEntry("BOOT-INF/classes/" + name));
        try (var in = type.getClassLoader().getResourceAsStream(name)) {
            in.transferTo((OutputStream) jar);
        }
        jar.closeEntry();
    }
}
