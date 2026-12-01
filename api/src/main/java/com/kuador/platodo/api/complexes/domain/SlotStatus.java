package com.kuador.platodo.api.complexes.domain;

/** Whether a slot of a court can still be booked. */
public enum SlotStatus {
    FREE,
    /** Taken by a booking that is not cancelled nor expired, or by a block. Not selectable. */
    OCCUPIED
}
