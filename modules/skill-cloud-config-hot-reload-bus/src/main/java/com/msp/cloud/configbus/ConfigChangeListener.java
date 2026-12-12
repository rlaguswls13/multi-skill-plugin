package com.msp.cloud.configbus;

import java.util.Map;

/**
 * Subscriber callback invoked when a matching configuration snapshot diff is published.
 */
@FunctionalInterface
public interface ConfigChangeListener {

    /**
     * @param diff            filtered diff containing only changes relevant to this subscription
     * @param currentSnapshot immutable full configuration snapshot after the publish
     */
    void onConfigChanged(ConfigDiff diff, Map<String, String> currentSnapshot);
}
