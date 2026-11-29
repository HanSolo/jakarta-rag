package eu.hansolo.rag.cdi;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigValue;
import org.eclipse.microprofile.config.spi.ConfigSource;
import org.eclipse.microprofile.config.spi.Converter;

import java.util.Map;
import java.util.Optional;


/**
 * Minimal Config for tests, so that no MicroProfile Config implementation is needed. Supports String, Boolean, Integer and Double.
 */
final class MapConfig implements Config {
    private final Map<String, String> values;


    MapConfig(final Map<String, String> values) { this.values = values; }


    @Override public <T> T getValue(final String propertyName, final Class<T> propertyType) { return getOptionalValue(propertyName, propertyType).orElseThrow(() -> new java.util.NoSuchElementException(propertyName)); }

    @Override public <T> Optional<T> getOptionalValue(final String propertyName, final Class<T> propertyType) {
        final String value = values.get(propertyName);
        if (value == null) { return Optional.empty(); }
        final Object converted;
        if (propertyType == String.class) { converted = value; }
        else if (propertyType == Boolean.class) { converted = Boolean.valueOf(value); }
        else if (propertyType == Integer.class) { converted = Integer.valueOf(value); }
        else if (propertyType == Double.class) { converted = Double.valueOf(value); }
        else { throw new UnsupportedOperationException(propertyType.getName()); }
        return Optional.of(propertyType.cast(converted));
    }

    @Override public ConfigValue getConfigValue(final String propertyName) { throw new UnsupportedOperationException(); }

    @Override public Iterable<String> getPropertyNames() { return values.keySet(); }

    @Override public Iterable<ConfigSource> getConfigSources() { return java.util.List.of(); }

    @Override public <T> Optional<Converter<T>> getConverter(final Class<T> forType) { return Optional.empty(); }

    @Override public <T> T unwrap(final Class<T> type) { throw new IllegalArgumentException(type.getName()); }
}
