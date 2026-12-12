package com.msp.msg.projection;

/**
 * Projection handler that updates a read model for each projected event.
 */
@FunctionalInterface
public interface ProjectionHandler {
    void handle(ProjectedEvent event);
}
