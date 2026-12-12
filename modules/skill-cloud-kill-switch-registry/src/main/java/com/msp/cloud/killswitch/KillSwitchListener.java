package com.msp.cloud.killswitch;

/**
 * Callback invoked whenever a kill-switch is tripped, reset, or expires.
 */
@FunctionalInterface
public interface KillSwitchListener {

    void onEvent(KillSwitchEvent event);
}
