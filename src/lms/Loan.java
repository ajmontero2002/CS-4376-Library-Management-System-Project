package lms;

import java.time.LocalDate;
import java.util.Objects;

public class Loan {
    private final Member member;
    private final Copy copy;
    private final LocalDate checkoutDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;

    // Member is the creator; a Loan derives its due date from its Copy.
    Loan(Member member, Copy copy, LocalDate checkoutDate) {
        this.member = Objects.requireNonNull(member);
        this.copy = Objects.requireNonNull(copy);
        this.checkoutDate = Objects.requireNonNull(checkoutDate);
        this.dueDate = checkoutDate.plusDays(copy.getLoanPeriodDays());
    }

    public boolean isOpen() {
        return returnDate == null;
    }

    public boolean isOverdue(LocalDate today) {
        Objects.requireNonNull(today);
        return isOpen() && dueDate.isBefore(today);
    }

    public void close(LocalDate today) {
        Objects.requireNonNull(today);
        if (!isOpen()) {
            throw new IllegalStateException("Loan is already closed");
        }
        if (today.isBefore(checkoutDate)) {
            throw new IllegalArgumentException("Return date cannot precede checkout date");
        }
        returnDate = today;
    }

    public boolean wasLate() {
        return returnDate != null && returnDate.isAfter(dueDate);
    }

    // Package-private access supports the associations without expanding the DCD's public API.
    Member member() { return member; }
    Copy copy() { return copy; }
    LocalDate checkoutDate() { return checkoutDate; }
    LocalDate dueDate() { return dueDate; }
    LocalDate returnDate() { return returnDate; }
}
