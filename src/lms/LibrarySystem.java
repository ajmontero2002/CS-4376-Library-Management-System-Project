package lms;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class LibrarySystem {
    private Member currentMember;
    private final List<Loan> sessionLoans = new ArrayList<>();
    private final Clock clock;
    private final Library library;
    private final NotificationService notifier;

    public LibrarySystem(Library library, NotificationService notifier, Clock clock) {
        this.library = Objects.requireNonNull(library);
        this.notifier = Objects.requireNonNull(notifier);
        this.clock = Objects.requireNonNull(clock);
    }

    public Member startCheckout(String memberId) {
        if (currentMember != null) {
            throw new IllegalStateException("End the current checkout before starting another");
        }
        Member member = library.findMember(memberId);
        if (member == null) {
            throw new IllegalArgumentException("Member not found: " + memberId);
        }
        currentMember = member;
        sessionLoans.clear();
        return member;
    }

    public Loan borrowCopy(String copyId) {
        if (currentMember == null) {
            throw new IllegalStateException("Call startCheckout(memberId) first");
        }
        LocalDate today = LocalDate.now(clock);
        refreshHolds(today);
        Copy c = library.findCopy(copyId);
        if (c == null) {
            throw new IllegalArgumentException("Copy not found: " + copyId);
        }
        Loan loan = currentMember.createLoan(c, today);
        sessionLoans.add(loan);
        return loan;
    }

    public List<Loan> endCheckout() {
        if (currentMember == null) {
            throw new IllegalStateException("No checkout session is active");
        }
        List<Loan> result = List.copyOf(sessionLoans);
        currentMember = null;
        sessionLoans.clear();
        return result;
    }

    public Loan returnCopy(String copyId) {
        LocalDate today = LocalDate.now(clock);
        refreshHolds(today);
        Loan loan = library.findOpenLoan(copyId);
        if (loan == null) {
            throw new IllegalStateException("No open loan for copy: " + copyId);
        }
        loan.close(today);
        Copy c = loan.copy();
        Reservation ready = c.title().onCopyReturned(c, today);
        if (ready != null) {
            notifyReady(ready);
        }
        return loan;
    }

    public Reservation reserveTitle(String memberId, String titleId) {
        LocalDate today = LocalDate.now(clock);
        refreshHolds(today);
        Member member = library.findMember(memberId);
        Title title = library.findTitle(titleId);
        if (member == null) {
            throw new IllegalArgumentException("Member not found: " + memberId);
        }
        if (title == null) {
            throw new IllegalArgumentException("Title not found: " + titleId);
        }
        return title.createReservation(member, today);
    }

    public List<Title> searchCatalog(String terms, ItemType type) {
        return library.searchTitles(terms, type);
    }

    private void refreshHolds(LocalDate today) {
        for (Reservation r : library.refreshHolds(today)) {
            notifyReady(r);
        }
    }

    private void notifyReady(Reservation r) {
        notifier.notifyHoldReady(r.member().memberId(), r.title().titleId());
    }
}
