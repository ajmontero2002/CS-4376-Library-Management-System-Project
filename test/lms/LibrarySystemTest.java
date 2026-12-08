package lms;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Dependency-free behavioral tests. Run with run-tests.sh or the README commands. */
public class LibrarySystemTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);
    private static int passed;

    private static class Fixture {
        final Library library = new Library();
        final Member a = member("A", MemberStatus.ACTIVE);
        final Member b = member("B", MemberStatus.ACTIVE);
        final Member c = member("C", MemberStatus.ACTIVE);
        final Member inactive = member("I", MemberStatus.INACTIVE);
        final List<String> notices = new ArrayList<>();
        final Title title = addTitle("T", "CP", ItemType.BOOK);
        final Copy copy = library.findCopy("CP");

        Member member(String id, MemberStatus status) {
            Member m = new Member(id, id, id + "@example.com", status);
            library.registerMember(m);
            return m;
        }

        Title addTitle(String id, String copyId, ItemType type) {
            Title t = new Title(id, "Title " + id, "Writer " + id, type);
            t.addCopy(new Copy(copyId, t));
            library.addTitle(t);
            return t;
        }

        LibrarySystem at(LocalDate day) {
            Clock clock = Clock.fixed(day.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
            return new LibrarySystem(library, (m, t) -> notices.add(m + ":" + t), clock);
        }

        Loan borrow(String member, String copyId, LocalDate day) {
            LibrarySystem s = at(day);
            s.startCheckout(member);
            Loan loan = s.borrowCopy(copyId);
            s.endCheckout();
            return loan;
        }

        Reservation holdForB() {
            borrow("A", "CP", DAY);
            Reservation r = at(DAY).reserveTitle("B", "T");
            at(DAY.plusDays(1)).returnCopy("CP");
            return r;
        }
    }

    public static void main(String[] args) {
        test("Book checkout creates linked loan with a 21-day due date", () -> {
            Fixture f = new Fixture();
            Loan loan = f.borrow("A", "CP", DAY);
            check(loan.member() == f.a && loan.copy() == f.copy, "Loan associations");
            eq(DAY, loan.checkoutDate());
            eq(DAY.plusDays(21), loan.dueDate());
            eq(CopyStatus.ON_LOAN, f.copy.status());
            eq(1, f.a.getOpenLoanCount());
            check(f.library.findOpenLoan("CP") == loan, "Open loan lookup");
        });
        test("Audiobook uses 14 days", () -> {
            Fixture f = new Fixture();
            f.addTitle("AUDIO", "CA", ItemType.AUDIOBOOK);
            eq(DAY.plusDays(14), f.borrow("A", "CA", DAY).dueDate());
        });
        test("DVD uses 7 days", () -> {
            Fixture f = new Fixture();
            f.addTitle("DVD", "CD", ItemType.DVD);
            eq(DAY.plusDays(7), f.borrow("A", "CD", DAY).dueDate());
        });
        test("Borrow requires an identified member", () -> {
            Fixture f = new Fixture();
            rejects(IllegalStateException.class, () -> f.at(DAY).borrowCopy("CP"));
            check(f.copy.isAvailable(), "Rejected request changed copy");
        });
        test("Unknown member is refused", () -> {
            Fixture f = new Fixture();
            LibrarySystem s = f.at(DAY);
            rejects(IllegalArgumentException.class, () -> s.startCheckout("missing"));
            s.startCheckout("A");
            s.endCheckout();
        });
        test("Unknown copy is refused without creating a loan", () -> {
            Fixture f = new Fixture();
            LibrarySystem s = f.at(DAY);
            s.startCheckout("A");
            rejects(IllegalArgumentException.class, () -> s.borrowCopy("missing"));
            eq(0, s.endCheckout().size());
            eq(0, f.a.getOpenLoanCount());
        });
        test("Inactive member cannot borrow", () -> {
            Fixture f = new Fixture();
            rejects(IllegalStateException.class, () -> f.borrow("I", "CP", DAY));
            check(f.copy.isAvailable(), "Copy should remain available");
        });
        test("The sixth active loan is rejected", () -> {
            Fixture f = new Fixture();
            for (int i = 1; i <= 5; i++) {
                f.addTitle("T" + i, "C" + i, ItemType.BOOK);
                f.borrow("A", "C" + i, DAY);
            }
            rejects(IllegalStateException.class, () -> f.borrow("A", "CP", DAY));
            eq(5, f.a.getOpenLoanCount());
            check(f.copy.isAvailable(), "Sixth copy must remain available");
        });
        test("An overdue loan blocks a new loan", () -> {
            Fixture f = new Fixture();
            f.addTitle("DVD", "CD", ItemType.DVD);
            f.borrow("A", "CD", DAY);
            check(f.a.hasOverdueLoan(DAY.plusDays(8)), "Overdue detection");
            rejects(IllegalStateException.class, () -> f.borrow("A", "CP", DAY.plusDays(8)));
            check(f.copy.isAvailable(), "Rejected borrow changed copy");
        });
        test("A loan due today is not overdue", () -> {
            Fixture f = new Fixture();
            Loan loan = f.borrow("A", "CP", DAY);
            check(!loan.isOverdue(DAY.plusDays(21)), "Due-date boundary");
            check(loan.isOverdue(DAY.plusDays(22)), "Day after due date");
        });
        test("A copy cannot be on loan to two members", () -> {
            Fixture f = new Fixture();
            Loan first = f.borrow("A", "CP", DAY);
            rejects(IllegalStateException.class, () -> f.borrow("B", "CP", DAY));
            eq(0, f.b.getOpenLoanCount());
            check(f.library.findOpenLoan("CP") == first, "First loan was changed");
        });
        test("Lost copies cannot be borrowed", () -> {
            Fixture f = new Fixture();
            Title t = new Title("LOST", "Lost book", "Author", ItemType.BOOK);
            t.addCopy(new Copy("CL", t, CopyStatus.LOST));
            f.library.addTitle(t);
            rejects(IllegalStateException.class, () -> f.borrow("A", "CL", DAY));
        });
        test("Checkout accumulates loans and returns an immutable session result", () -> {
            Fixture f = new Fixture();
            f.addTitle("OTHER", "CO", ItemType.DVD);
            LibrarySystem s = f.at(DAY);
            s.startCheckout("A");
            s.borrowCopy("CP");
            s.borrowCopy("CO");
            List<Loan> result = s.endCheckout();
            eq(2, result.size());
            rejects(UnsupportedOperationException.class, result::clear);
            rejects(IllegalStateException.class, () -> s.borrowCopy("CP"));
            s.startCheckout("B");
            eq(0, s.endCheckout().size());
            eq(2, result.size());
        });
        test("Starting another checkout does not replace the current member", () -> {
            Fixture f = new Fixture();
            LibrarySystem s = f.at(DAY);
            s.startCheckout("A");
            rejects(IllegalStateException.class, () -> s.startCheckout("B"));
            check(s.borrowCopy("CP").member() == f.a, "Wrong session owner");
            s.endCheckout();
        });
        test("Return without reservations closes the loan and releases the copy", () -> {
            Fixture f = new Fixture();
            Loan loan = f.borrow("A", "CP", DAY);
            check(f.at(DAY.plusDays(1)).returnCopy("CP") == loan, "Wrong returned loan");
            check(!loan.isOpen() && f.copy.isAvailable(), "Return state");
            eq(DAY.plusDays(1), loan.returnDate());
            eq(0, f.a.getOpenLoanCount());
            eq(1, f.a.loans().size());
            eq(0, f.notices.size());
        });
        test("Late returns stay in history but no longer block borrowing", () -> {
            Fixture f = new Fixture();
            Loan loan = f.borrow("A", "CP", DAY);
            f.at(DAY.plusDays(22)).returnCopy("CP");
            check(loan.wasLate(), "Late history missing");
            check(!loan.isOverdue(DAY.plusDays(22)), "Closed loan is not currently overdue");
            check(f.a.canBorrow(DAY.plusDays(22)), "Returned item still blocks borrower");
        });
        test("A second return is rejected", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            LibrarySystem s = f.at(DAY);
            s.returnCopy("CP");
            rejects(IllegalStateException.class, () -> s.returnCopy("CP"));
            rejects(IllegalStateException.class, () -> s.returnCopy("missing"));
        });
        test("Return date cannot precede checkout", () -> {
            Fixture f = new Fixture();
            Loan loan = f.borrow("A", "CP", DAY);
            rejects(IllegalArgumentException.class, () -> loan.close(DAY.minusDays(1)));
            check(loan.isOpen(), "Invalid close changed the loan");
        });
        test("Cannot reserve when a copy is available", () -> {
            Fixture f = new Fixture();
            rejects(IllegalStateException.class, () -> f.at(DAY).reserveTitle("B", "T"));
            eq(0, f.b.reservations().size());
        });
        test("Reservation links member and title and records its request date", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            Reservation r = f.at(DAY).reserveTitle("B", "T");
            eq(ReservationStatus.PENDING, r.status());
            check(r.member() == f.b && r.title() == f.title, "Reservation associations");
            eq(DAY, r.requestDate());
            eq(1, f.title.getQueuePosition(r));
            check(f.b.reservations().contains(r), "Member does not reference reservation");
        });
        test("Duplicate pending reservations are rejected", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            f.at(DAY).reserveTitle("B", "T");
            rejects(IllegalStateException.class, () -> f.at(DAY).reserveTitle("B", "T"));
            eq(1, f.b.reservations().size());
        });
        test("Duplicate ready reservations are rejected", () -> {
            Fixture f = new Fixture();
            f.holdForB();
            rejects(IllegalStateException.class, () -> f.at(DAY.plusDays(1)).reserveTitle("B", "T"));
        });
        test("Inactive members cannot reserve", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            rejects(IllegalStateException.class, () -> f.at(DAY).reserveTitle("I", "T"));
        });
        test("Members cannot reserve a title they already have on loan", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            rejects(IllegalStateException.class, () -> f.at(DAY).reserveTitle("A", "T"));
        });
        test("Unknown member and title IDs are refused for reservations", () -> {
            Fixture f = new Fixture();
            rejects(IllegalArgumentException.class, () -> f.at(DAY).reserveTitle("unknown", "T"));
            rejects(IllegalArgumentException.class, () -> f.at(DAY).reserveTitle("B", "unknown"));
        });
        test("Return allocates the oldest pending reservation and notifies once", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            Reservation first = f.at(DAY).reserveTitle("B", "T");
            Reservation second = f.at(DAY).reserveTitle("C", "T");
            eq(2, f.title.getQueuePosition(second));
            f.at(DAY.plusDays(1)).returnCopy("CP");
            eq(ReservationStatus.READY, first.status());
            eq(ReservationStatus.PENDING, second.status());
            eq(CopyStatus.ON_HOLD_SHELF, f.copy.status());
            check(f.copy.heldFor() == first && first.heldCopy() == f.copy, "Held-copy association");
            eq(DAY.plusDays(4), first.holdExpiresOn());
            eq(0, f.title.getQueuePosition(first));
            eq(1, f.title.getQueuePosition(second));
            eq(List.of("B:T"), f.notices);
        });
        test("Another member cannot borrow a held copy", () -> {
            Fixture f = new Fixture();
            Reservation r = f.holdForB();
            rejects(IllegalStateException.class, () -> f.borrow("C", "CP", DAY.plusDays(1)));
            eq(ReservationStatus.READY, r.status());
            eq(0, f.c.getOpenLoanCount());
            eq(List.of("B:T"), f.notices);
        });
        test("Held-copy pickup fulfills the reservation and creates a new loan", () -> {
            Fixture f = new Fixture();
            Reservation r = f.holdForB();
            Loan loan = f.borrow("B", "CP", DAY.plusDays(1));
            check(loan.member() == f.b && loan.isOpen(), "Pickup loan");
            eq(ReservationStatus.FULFILLED, r.status());
            eq(CopyStatus.ON_LOAN, f.copy.status());
            check(f.copy.heldFor() == null && r.heldCopy() == null, "Hold links not cleared");
            check(!f.title.hasActiveReservationFor(f.b), "Fulfilled reservation still active");
        });
        test("The next queued member receives the next returned copy", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            Reservation b = f.at(DAY).reserveTitle("B", "T");
            Reservation c = f.at(DAY).reserveTitle("C", "T");
            f.at(DAY.plusDays(1)).returnCopy("CP");
            f.borrow("B", "CP", DAY.plusDays(1));
            f.at(DAY.plusDays(2)).returnCopy("CP");
            eq(ReservationStatus.FULFILLED, b.status());
            eq(ReservationStatus.READY, c.status());
            eq(List.of("B:T", "C:T"), f.notices);
        });
        test("Cancelled pending reservations are skipped", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            Reservation b = f.at(DAY).reserveTitle("B", "T");
            Reservation c = f.at(DAY).reserveTitle("C", "T");
            b.cancel();
            eq(0, f.title.getQueuePosition(b));
            eq(1, f.title.getQueuePosition(c));
            f.at(DAY).returnCopy("CP");
            eq(ReservationStatus.READY, c.status());
            eq(List.of("C:T"), f.notices);
        });
        test("Cancelling a ready hold releases it and the next operation advances the queue", () -> {
            Fixture f = new Fixture();
            Reservation b = f.holdForB();
            Reservation c = f.at(DAY.plusDays(1)).reserveTitle("C", "T");
            b.cancel();
            check(f.copy.isAvailable() && b.heldCopy() == null, "Cancelled hold was not released");
            f.borrow("C", "CP", DAY.plusDays(1));
            eq(ReservationStatus.FULFILLED, c.status());
            eq(List.of("B:T", "C:T"), f.notices);
        });
        test("Hold pickup is allowed on the pickup deadline", () -> {
            Fixture f = new Fixture();
            Reservation b = f.holdForB();
            f.borrow("B", "CP", DAY.plusDays(4));
            eq(ReservationStatus.FULFILLED, b.status());
        });
        test("Expired holds pass to the next pending member", () -> {
            Fixture f = new Fixture();
            Reservation b = f.holdForB();
            Reservation c = f.at(DAY.plusDays(1)).reserveTitle("C", "T");
            rejects(IllegalStateException.class, () -> f.borrow("B", "CP", DAY.plusDays(5)));
            eq(ReservationStatus.EXPIRED, b.status());
            eq(ReservationStatus.READY, c.status());
            check(f.copy.heldFor() == c, "Expired hold did not advance");
            eq(DAY.plusDays(8), c.holdExpiresOn());
            eq(List.of("B:T", "C:T"), f.notices);
        });
        test("Expired holds without a queue release the copy", () -> {
            Fixture f = new Fixture();
            Reservation b = f.holdForB();
            f.borrow("C", "CP", DAY.plusDays(5));
            eq(ReservationStatus.EXPIRED, b.status());
            eq(CopyStatus.ON_LOAN, f.copy.status());
            eq(List.of("B:T"), f.notices);
        });
        test("Two returned copies are allocated to different waiting members", () -> {
            Fixture f = new Fixture();
            Copy second = new Copy("CP2", f.title);
            f.title.addCopy(second);
            f.borrow("A", "CP", DAY);
            f.borrow("A", "CP2", DAY);
            Reservation b = f.at(DAY).reserveTitle("B", "T");
            Reservation c = f.at(DAY).reserveTitle("C", "T");
            f.at(DAY).returnCopy("CP");
            f.at(DAY).returnCopy("CP2");
            check(f.copy.heldFor() == b && second.heldFor() == c, "Hold assigned twice");
            eq(List.of("B:T", "C:T"), f.notices);
        });
        test("Invalid reservation state transitions are rejected", () -> {
            Fixture f = new Fixture();
            f.borrow("A", "CP", DAY);
            Reservation r = f.at(DAY).reserveTitle("B", "T");
            rejects(IllegalStateException.class, r::markFulfilled);
            r.cancel();
            rejects(IllegalStateException.class, () -> r.markReady(DAY));
            rejects(IllegalStateException.class, r::cancel);
        });
        test("Search supports case-insensitive creator/title matching and type filtering", () -> {
            Fixture f = new Fixture();
            f.addTitle("DVD", "CD", ItemType.DVD);
            LibrarySystem s = f.at(DAY);
            eq(2, s.searchCatalog("WRITER", null).size());
            eq(1, s.searchCatalog("writer", ItemType.DVD).size());
            eq(1, s.searchCatalog("title dvd", null).size());
            eq(0, s.searchCatalog("no match", null).size());
            eq(1, f.title.countAvailableCopies());
            eq(0, f.a.getOpenLoanCount());
            rejects(IllegalArgumentException.class, () -> s.searchCatalog("  ", null));
            rejects(UnsupportedOperationException.class, () -> s.searchCatalog("title", null).clear());
        });
        test("Duplicate IDs and mismatched association links are rejected", () -> {
            Fixture f = new Fixture();
            rejects(IllegalArgumentException.class, () -> f.library.registerMember(f.a));
            rejects(IllegalArgumentException.class, () -> f.library.addTitle(f.title));
            rejects(IllegalArgumentException.class, () -> f.title.addCopy(new Copy("CP", f.title)));
            Title other = new Title("X", "Other", "Writer", ItemType.BOOK);
            rejects(IllegalArgumentException.class, () -> other.addCopy(f.copy));
            other.addCopy(new Copy("CP", other));
            rejects(IllegalArgumentException.class, () -> f.library.addTitle(other));
            f.borrow("A", "CP", DAY);
            Reservation r = f.at(DAY).reserveTitle("B", "T");
            rejects(IllegalArgumentException.class, () -> f.c.addReservation(r));
        });

        System.out.println("\nAll " + passed + " behavioral tests passed.");
    }

    private static void test(String name, Runnable body) {
        try {
            body.run();
            passed++;
            System.out.println("PASS: " + name);
        } catch (Throwable failure) {
            System.err.println("FAIL: " + name);
            throw failure;
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void eq(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static void rejects(Class<? extends RuntimeException> expected, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            if (expected.isInstance(exception)) return;
            throw new AssertionError("Expected " + expected.getSimpleName()
                    + ", got " + exception.getClass().getSimpleName(), exception);
        }
        throw new AssertionError("Expected " + expected.getSimpleName() + " but the operation succeeded");
    }
}
