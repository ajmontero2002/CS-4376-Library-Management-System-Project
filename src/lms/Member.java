package lms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Member {
    private final String memberId;
    private final String name;
    private final String email;
    private final MemberStatus status;
    private final List<Loan> loans = new ArrayList<>();
    private final List<Reservation> reservations = new ArrayList<>();
    private static final int LOAN_LIMIT = 5;

    public Member(String memberId, String name, String email, MemberStatus status) {
        this.memberId = Objects.requireNonNull(memberId, "Member ID is required");
        this.name = Objects.requireNonNull(name);
        this.email = Objects.requireNonNull(email);
        this.status = Objects.requireNonNull(status);
    }

    public boolean canBorrow(LocalDate today) {
        return status == MemberStatus.ACTIVE
                && !hasOverdueLoan(today) && getOpenLoanCount() < LOAN_LIMIT;
    }

    public boolean hasOverdueLoan(LocalDate today) {
        Objects.requireNonNull(today);
        return loans.stream().anyMatch(loan -> loan.isOverdue(today));
    }

    public boolean hasTitleOnLoan(Title t) {
        Objects.requireNonNull(t);
        return loans.stream().anyMatch(loan -> loan.isOpen() && loan.copy().title() == t);
    }

    public Loan createLoan(Copy c, LocalDate today) {
        Objects.requireNonNull(c);
        Objects.requireNonNull(today);
        if (!canBorrow(today)) {
            String reason = status != MemberStatus.ACTIVE ? "Member is inactive"
                    : hasOverdueLoan(today) ? "Member has an overdue loan"
                    : "Member has reached the 5-loan limit";
            throw new IllegalStateException(reason);
        }
        if (!c.isBorrowableBy(this)) {
            throw new IllegalStateException("Copy " + c.copyId() + " is not available to this member");
        }
        Reservation hold = c.heldFor();
        if (hold != null && today.isAfter(hold.holdExpiresOn())) {
            throw new IllegalStateException("The hold for copy " + c.copyId() + " has expired");
        }
        Loan loan = new Loan(this, c, today);
        c.markOnLoan();
        loans.add(loan);
        return loan;
    }

    public Loan findOpenLoan(Copy c) {
        return loans.stream().filter(loan -> loan.isOpen() && loan.copy() == c)
                .findFirst().orElse(null);
    }

    public void addReservation(Reservation r) {
        Objects.requireNonNull(r);
        if (r.member() != this) {
            throw new IllegalArgumentException("Reservation belongs to another member");
        }
        if (!reservations.contains(r)) {
            reservations.add(r);
        }
    }

    public int getOpenLoanCount() {
        return (int) loans.stream().filter(Loan::isOpen).count();
    }

    String memberId() { return memberId; }
    MemberStatus status() { return status; }
    List<Loan> loans() { return List.copyOf(loans); }
    List<Reservation> reservations() { return List.copyOf(reservations); }
}
