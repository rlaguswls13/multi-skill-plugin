package com.msp.obs.jsonlog;

/**
 * Target structured JSON log schema format.
 */
public enum LogSchema {
    /** Elastic Common Schema (ECS). */
    ECS,
    /** Google Cloud Logging structured JSON format. */
    GCP_CLOUD_LOGGING,
    /** Datadog Logs JSON format. */
    DATADOG
}
