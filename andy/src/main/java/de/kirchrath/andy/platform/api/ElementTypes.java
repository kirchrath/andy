package de.kirchrath.andy.platform.api;

/**
 * The element types the owners of the tenant of the context switched on or off. Implemented by the {@code analysis} module (here,
 * so that no module depends on it); sources use it to skip the types that are off.
 */
public interface ElementTypes {

    boolean isEnabled(ElementKind kind);
}
