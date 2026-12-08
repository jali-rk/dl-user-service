package com.dopamine.userservice.domain;

/**
 * What happened in an email change attempt.
 */
public enum EmailChangeEvent {
    /** Student asked to change their email; a confirmation link was issued. */
    REQUESTED,
    /** Student clicked the link and the email was changed. */
    CONFIRMED
}
