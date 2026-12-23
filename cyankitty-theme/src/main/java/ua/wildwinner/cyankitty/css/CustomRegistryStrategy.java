package ua.wildwinner.cyankitty.css;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.spi.RegistryContributor;
import org.eclipse.core.runtime.spi.RegistryStrategy;

import java.io.File;

@Slf4j
public class CustomRegistryStrategy extends RegistryStrategy {
    public CustomRegistryStrategy(File[] storageDirs, boolean[] cacheReadOnly) {
        super(storageDirs, cacheReadOnly);
    }

    @Override
    public Object createExecutableExtension(RegistryContributor contributor, String className, String overridenContributorName) throws CoreException {
        try {
            return super.createExecutableExtension(contributor, className, overridenContributorName);
        } catch (CoreException e) {
            if (e.getMessage().contains("unable to find class")) {
                return loadWithLocalCl(className);
            }
            throw e;
        }
    }

    private Object loadWithLocalCl(String className) throws CoreException {
        Class<?> classInstance;
        ClassLoader localCl = CustomRegistryStrategy.class.getClassLoader();

        String message;
        try {
            classInstance = localCl.loadClass(className);
        } catch (ClassNotFoundException e) {
            message = "CustomRegistryStrategy unable to find class " + className;
            log.warn("Extension class {} is declared in the registry but is not present on the classpath"
                    + " (classloader: {}); check the plugin.xml resource matches the e4 jar version",
                    className, localCl);
            throw new CoreException(new Status(4, "org.eclipse.equinox.registry", 1, message, e));
        }

        try {
            Object instance = classInstance.newInstance();
            log.debug("Resolved extension class {} via local classloader fallback", className);
            return instance;
        } catch (Exception var8) {
            message = "CustomRegistryStrategy unable to instance class " + className;
            log.warn("Extension class {} found but could not be instantiated", className, var8);
            throw new CoreException(new Status(4, "org.eclipse.equinox.registry", 1, message, var8));
        }
    }
}
