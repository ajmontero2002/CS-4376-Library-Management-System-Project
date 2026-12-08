package lms;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** A scripted demonstration, separate from the DCD's domain classes. */
public class Demo {
    public static void main(String[] args) {
        LocalDate day = LocalDate.of(2026, 11, 30);
        Library library = new Library(List.of(new Librarian("L001", "Sam")));
        Member alice = new Member("M001", "Alice", "alice@example.com", MemberStatus.ACTIVE);
        Member bob = new Member("M002", "Bob", "bob@example.com", MemberStatus.ACTIVE);
        Member carol = new Member("M003", "Carol", "carol@example.com", MemberStatus.ACTIVE);
        library.registerMember(alice);
        library.registerMember(bob);
        library.registerMember(carol);

        Title book = new Title("T001", "The Hobbit", "J. R. R. Tolkien", ItemType.BOOK);
        Copy copy = new Copy("C001", book);
        book.addCopy(copy);
        library.addTitle(book);

        LibrarySystem system = controller(library, day);
        System.out.println("LIBRARY MANAGEMENT SYSTEM - PARTIAL IMPLEMENTATION");
        System.out.println("Demo date: " + day + ". All data is in memory.\n");

        System.out.println("UC1 - BORROW ITEM");
        system.startCheckout("M001");
        Loan aliceLoan = system.borrowCopy("C001");
        List<Loan> checkedOut = system.endCheckout();
        System.out.println("Alice borrowed: " + book.title());
        System.out.println("Checkout: " + aliceLoan.checkoutDate() + "; due: " + aliceLoan.dueDate());
        System.out.println("Copy status: " + copy.status() + "; session loans: " + checkedOut.size());

        System.out.println("\nUC3 - RESERVE UNAVAILABLE ITEM");
        Reservation bobReservation = system.reserveTitle("M002", "T001");
        System.out.println("Bob reserved the title. Status: " + bobReservation.status());
        System.out.println("Bob's queue position: " + book.getQueuePosition(bobReservation));
        Reservation carolReservation = system.reserveTitle("M003", "T001");
        System.out.println("Carol's queue position: " + book.getQueuePosition(carolReservation));

        System.out.println("\nUC2 - RETURN ITEM WITH A WAITING RESERVATION");
        system = controller(library, day.plusDays(1));
        Loan returned = system.returnCopy("C001");
        System.out.println("Alice's loan closed: " + !returned.isOpen() + "; late: " + returned.wasLate());
        System.out.println("Copy status: " + copy.status());
        System.out.println("Bob's reservation: " + bobReservation.status()
                + "; pickup deadline: " + bobReservation.holdExpiresOn());
        System.out.println("Carol is still waiting. Queue position: " + book.getQueuePosition(carolReservation));

        System.out.println("\nUC1 - HELD-COPY PICKUP");
        system.startCheckout("M003");
        try {
            system.borrowCopy("C001");
            throw new AssertionError("A copy held for Bob must not be lent to Carol");
        } catch (IllegalStateException expected) {
            System.out.println("Carol's attempt refused: " + expected.getMessage());
        }
        system.endCheckout();
        system.startCheckout("M002");
        Loan bobLoan = system.borrowCopy("C001");
        system.endCheckout();
        System.out.println("Bob picked up the held copy. Due: " + bobLoan.dueDate());
        System.out.println("Reservation status: " + bobReservation.status());
        System.out.println("Copy status: " + copy.status());
        System.out.println("\nDemonstration completed successfully.");
    }

    private static LibrarySystem controller(Library library, LocalDate day) {
        Clock clock = Clock.fixed(day.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new LibrarySystem(library, new ConsoleNotificationService(), clock);
    }
}
