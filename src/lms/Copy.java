package lms;

import java.util.Objects;

public class Copy {
    private final String copyId;
    private CopyStatus status;
    private final Title title;
    private Reservation heldFor;

    public Copy(String copyId, Title title) {
        this(copyId, title, CopyStatus.AVAILABLE);
    }

    public Copy(String copyId, Title title, CopyStatus status) {
        this.copyId = Objects.requireNonNull(copyId, "Copy ID is required");
        this.title = Objects.requireNonNull(title);
        this.status = Objects.requireNonNull(status);
        if (status == CopyStatus.ON_LOAN || status == CopyStatus.ON_HOLD_SHELF) {
            throw new IllegalArgumentException("Use borrowing or hold operations to assign this status");
        }
    }

    public boolean isAvailable() {
        return status == CopyStatus.AVAILABLE;
    }

    public boolean isBorrowableBy(Member m) {
        return m != null && (isAvailable() || (status == CopyStatus.ON_HOLD_SHELF
                && heldFor != null && heldFor.status() == ReservationStatus.READY
                && heldFor.member() == m));
    }

    public int getLoanPeriodDays() {
        return title.getLoanPeriodDays();
    }

    public void markOnLoan() {
        if (!isAvailable() && status != CopyStatus.ON_HOLD_SHELF) {
            throw new IllegalStateException("Copy " + copyId + " cannot be put on loan");
        }
        if (heldFor != null) {
            heldFor.markFulfilled();
        }
        status = CopyStatus.ON_LOAN;
    }

    public void markAvailable() {
        if (heldFor != null) {
            throw new IllegalStateException("Resolve the active hold before making the copy available");
        }
        status = CopyStatus.AVAILABLE;
    }

    public void placeOnHold(Reservation r) {
        Objects.requireNonNull(r);
        if (!isAvailable() || heldFor != null || r.title() != title
                || r.status() != ReservationStatus.READY || r.heldCopy() != null) {
            throw new IllegalStateException("Copy and reservation cannot be linked as a hold");
        }
        heldFor = r;
        r.attachCopy(this);
        status = CopyStatus.ON_HOLD_SHELF;
    }

    void clearHold(Reservation r) {
        if (heldFor == r) {
            heldFor = null;
            status = CopyStatus.AVAILABLE;
        }
    }

    String copyId() { return copyId; }
    CopyStatus status() { return status; }
    Title title() { return title; }
    Reservation heldFor() { return heldFor; }
}
