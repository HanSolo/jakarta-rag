package eu.hansolo.rag.cdi;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Set;


/**
 * Small helper to detect whether a CDI bean already offers a given type, ignoring generic parameters.
 */
public final class BeanTypes {


    private BeanTypes() {}


    public static Class<?> rawType(final Type type) {
        if (type instanceof Class<?> clazz) { return clazz; }
        if (type instanceof ParameterizedType parameterizedType && parameterizedType.getRawType() instanceof Class<?> clazz) { return clazz; }
        return null;
    }

    public static boolean containsRawType(final Set<Type> types, final Class<?> target) {
        for (Type type : types) {
            if (target.equals(rawType(type))) { return true; }
        }
        return false;
    }
}
