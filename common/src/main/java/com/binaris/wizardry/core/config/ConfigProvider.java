package com.binaris.wizardry.core.config;

import com.binaris.wizardry.core.config.option.ConfigOption;
import com.binaris.wizardry.core.config.util.ConfigType;

import java.util.Collection;
import java.util.Locale;

public interface ConfigProvider {
    String getModid();

    ConfigType getType();

    default String getConfigName() {
        return getModid() + "-" + getType().name().toLowerCase(Locale.ROOT);
    }

    Collection<ConfigOption<?>> build();
}
