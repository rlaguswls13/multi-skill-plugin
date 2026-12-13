package com.msp.obs.mdcbridge;

/**
 * AutoCloseable scope that restores the previous {@link MdcContext} on {@link #close()}.
 */
public interface MdcScope extends AutoCloseable {

    @Override
    void close();
}
