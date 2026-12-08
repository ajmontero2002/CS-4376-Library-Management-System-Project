package lms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class Title {
    private final String titleId;
    private final String title;
    private final String creator;
    private final ItemType itemType;
    private final List<Copy> copies = new ArrayList<>();
    private final List<Reservation> reservationQueue = new ArrayList<>();

    public Title(String titleId, String title, String creator, ItemType itemType) {
        this.titleId = Objects.requireNonNull(titleId, "Title ID is required");
        this.title = Objects.requireNonNull(title);
        this.creator = Objects.requireNonNull(creator);
        this.itemType = Objects.requireNonNull(itemType);
    }

    public int getLoanPeriodDays() {
        return itemType.getLoanPeriodDays();
    }

    public boolean hasAvailableCopy() {
        return copies.stream().anyMatch(Copy::isAvailable);
    }

    public int countAvailableCopies() {
        return (int) copies.stream().filter(Copy::isAvailable).count();
    }

    public Copy findCopy(String copyId) {
        return copies.stream().filter(c -> c.copyId().equals(copyId)).findFirst().orElse(null);
    }

    public void addCopy(Copy c) {
        Objects.requireNonNull(c);
        if (c.title() != this) {
            throw new IllegalArgumentException("Copy belongs to another title");
        }
        if (findCopy(c.copyId()) != null) {
            throw new IllegalArgumentException("Duplicate copy ID: " + c.copyId());
        }
        copies.add(c);
    }

    public boolean hasActiveReservationFor(Member m) {
        return reservationQueue.stream().anyMatch(r -> r.member() == m && r.isActive());
    }

    public Reservation createReservation(Member m, LocalDate today) {
        Objects.requireNonNull(m);
        Objects.requireNonNull(today);
        if (m.status() != MemberStatus.ACTIVE) {
            throw new IllegalStateException("Member is inactive");
        }
        if (hasAvailableCopy()) {
            throw new IllegalStateException("A copy is available; borrow it instead");
        }
        if (hasActiveReservationFor(m)) {
            throw new IllegalStateException("Member already has an active reservation for this title");
        }
        if (m.hasTitleOnLoan(this)) {
            throw new IllegalStateException("Member already has this title on loan");
        }
        Reservation r = new Reservation(m, this, today);
        reservationQueue.add(r);
        m.addReservation(r);
        return r;
    }

    public Reservation onCopyReturned(Copy c, LocalDate today) {
        Objects.requireNonNull(today);
        if (c == null || c.title() != this || !copies.contains(c)) {
            throw new IllegalArgumentException("Returned copy does not belong to this title");
        }
        c.markAvailable();
        Reservation next = reservationQueue.stream().filter(Reservation::isPending)
                .findFirst().orElse(null);
        if (next != null) {
            next.markReady(today);
            c.placeOnHold(next);
        }
        return next;
    }

    public int getQueuePosition(Reservation r) {
        int position = 0;
        for (Reservation candidate : reservationQueue) {
            if (candidate.isPending()) {
                position++;
                if (candidate == r) {
                    return position;
                }
            }
        }
        return 0; // A ready or completed reservation is no longer waiting in line.
    }

    public boolean matches(String terms, ItemType type) {
        Objects.requireNonNull(terms);
        String query = terms.strip().toLowerCase(Locale.ROOT);
        return !query.isEmpty() && (type == null || type == itemType)
                && (title.toLowerCase(Locale.ROOT).contains(query)
                    || creator.toLowerCase(Locale.ROOT).contains(query));
    }

    // The DCD has no timer operation. The controller invokes this internal helper
    // before borrow/return/reserve, using its injected Clock.
    List<Reservation> refreshHolds(LocalDate today) {
        for (Copy c : copies) {
            Reservation r = c.heldFor();
            if (r != null && r.status() == ReservationStatus.READY
                    && today.isAfter(r.holdExpiresOn())) {
                r.expire();
            }
        }
        List<Reservation> newlyReady = new ArrayList<>();
        for (Copy c : copies) {
            if (c.isAvailable() && reservationQueue.stream().anyMatch(Reservation::isPending)) {
                newlyReady.add(onCopyReturned(c, today));
            }
        }
        return newlyReady;
    }

    String titleId() { return titleId; }
    String title() { return title; }
    List<Copy> copies() { return List.copyOf(copies); }
}
