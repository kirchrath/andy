package de.kirchrath.andy.local;

import java.io.File;
import java.net.URL;
import java.util.Collection;

import org.springframework.boot.loader.launch.Archive;
import org.springframework.boot.loader.launch.JarLauncher;

/**
 * Starts a service from its executable jar inside this process. The service gets a class loader of its own whose parent is only
 * the platform, so it sees nothing of the other services (not their classes, their {@code application.yml} or their Flyway
 * migrations).
 */
final class ServiceLauncher extends JarLauncher {

    private final File jar;

    private ServiceLauncher(File jar) throws Exception {
        super(Archive.create(jar));
        this.jar = jar;
    }

    static void start(File jar, String... arguments) throws Exception {
        // The launcher makes the class loader of the service the one of the thread; this process goes on with its own.
        var own = Thread.currentThread().getContextClassLoader();
        try {
            new ServiceLauncher(jar).launch(arguments);
        } finally {
            Thread.currentThread().setContextClassLoader(own);
        }
    }

    @Override
    protected ClassLoader createClassLoader(Collection<URL> urls) throws Exception {
        // The repackager of Spring Boot leaves the files below META-INF/ (e.g. the list of auto-configurations of the service
        // itself) at the root of the jar, where the launcher does not look; the class path gets the root as its last entry.
        var classPath = new java.util.ArrayList<>(urls);
        classPath.add(new URL("jar:" + jar.toURI() + "!/"));
        return new org.springframework.boot.loader.launch.LaunchedClassLoader(
                isExploded(), getArchive(), classPath.toArray(new URL[0]), ClassLoader.getPlatformClassLoader());
    }

    /**
     * Every Tomcat registers a JVM-wide URL stream handler factory, which only the first may do; the others would fail with
     * "factory already defined". The services do not need it (it serves {@code war:} URLs), so it is switched off in all of them.
     */
    @Override
    protected void launch(ClassLoader classLoader, String mainClassName, String[] args) throws Exception {
        try {
            classLoader.loadClass("org.apache.catalina.webresources.TomcatURLStreamHandlerFactory")
                    .getMethod("disable")
                    .invoke(null);
        } catch (ClassNotFoundException noTomcat) {
            // a service without embedded Tomcat has nothing to switch off
        }
        super.launch(classLoader, mainClassName, args);
    }
}
