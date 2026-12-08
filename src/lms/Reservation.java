package lms;

import java.time.LocalDate;
import java.util.Objects;

public class Reservation {
    private final Member member;
    private final Title title;
    private final LocalDate requestDate;
    private LocalDate holdExpiresOn;
    private ReservationStatus status = ReservationStatus.PENDING;
    private Copy heldCopy;

    // Title creates reservations and controls their ordering.
    Reservation(Member member, Title title, LocalDate requestDate) {
        this.member = Objects.requireNonNull(member);
        this.title = Objects.requireNonNull(title);
        this.requestDate = Objects.requireNonNull(requestDate);
    }

    public boolean isPending() {
        return status == ReservationStatus.PENDING;
    }

    public boolean isActive() {
        return status == ReservationStatus.PENDING || status == ReservationStatus.READY;
    }

    public void markReady(LocalDate today) {
        Objects.requireNonNull(today);
        if (!isPending()) {
            throw new IllegalStateException("Only a pending reservation can become ready");
        }
        if (today.isBefore(requestDate)) {
            throw new IllegalArgumentException("Pickup readiness cannot precede the request date");
        }
        holdExpiresOn = today.plusDays(3);
        status = ReservationStatus.READY;
    }

    public void markFulfilled() {
        if (status != ReservationStatus.READY || heldCopy == null) {
            throw new IllegalStateException("Only a ready reservation with a held copy can be fulfilled");
        }
        status = ReservationStatus.FULFILLED;
        releaseCopy();
    }

    public void cancel() {
        if (!isActive()) {
            throw new IllegalStateException("Only an active reservation can be cancelled");
        }
        status = ReservationStatus.CANCELLED;
        releaseCopy();
    }

    void expire() {
        if (status != ReservationStatus.READY) {
            throw new IllegalStateException("Only a ready reservation can expire");
        }
        status = ReservationStatus.EXPIRED;
        releaseCopy();
    }

    private void releaseCopy() {
        if (heldCopy != null) {
            Copy c = heldCopy;
            heldCopy = null;
            c.clearHold(this);
        }
    }

    void attachCopy(Copy c) { heldCopy = c; }
    Member member() { return member; }
    Title title() { return title; }
    Copy heldCopy() { return heldCopy; }
    LocalDate requestDate() { return requestDate; }
    LocalDate holdExpiresOn() { return holdExpiresOn; }
    ReservationStatus status() { return status; }
}
