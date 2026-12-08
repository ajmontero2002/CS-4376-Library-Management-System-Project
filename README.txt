LIBRARY MANAGEMENT SYSTEM - PARTIAL JAVA IMPLEMENTATION

Purpose
-------
Demonstrate UC1 Borrow Item, UC2 Return Item, and UC3 Reserve Item using
the classes, public operations, and associations in the supplied dcd.drawio.
All data is stored in memory. No GUI, database, network access, external
Java libraries, or build-tool installation is needed.

Requirements and running
------------------------
Use JDK 17 or later. Java 21 was used for verification.

Mac/Linux, from this folder:
  sh run-demo.sh
  sh run-tests.sh

Windows or any terminal, from this folder:
  mkdir out
  javac --release 17 -d out src/lms/*.java
  java -cp out lms.Demo

To run the tests manually in terminal:
  javac --release 17 -d out src/lms/*.java test/lms/*.java
  java -cp out lms.LibrarySystemTest

In VS Code, open this LMS-Java folder. Open src/lms/Demo.java and run its
main method, or use the terminal commands above. A Java extension is optional
when using the terminal. Tests throw AssertionError on failure, so they do
not depend on enabling Java's -ea option.

VS Code shortcut on Mac: press Command+Shift+B to run the library demo.
This uses the included workspace task and does not require a Java extension.
To check the tests, choose Terminal > Run Task > Run library tests.
You can also open LMS-Java.code-workspace using File > Open Workspace from
File. It opens this project folder with its workspace settings and run tasks.

The demonstration uses a fixed clock starting on 2026-11-30. Dates and output
stay the same during the presentation. A real deployment could instead supply
Clock.systemDefaultZone() to the LibrarySystem constructor.

What the demonstration shows
----------------------------
1. Alice borrows the only copy of a book; a Loan and due date are recorded.
2. Bob and Carol reserve the unavailable title in that order.
3. Alice returns the copy. Bob's reservation becomes READY, the copy becomes
   ON_HOLD_SHELF, and ConsoleNotificationService prints a pickup notification.
4. Carol cannot borrow Bob's held copy.
5. Bob picks it up. His reservation becomes FULFILLED, its hold links are
   cleared, and his new Loan is recorded. Carol remains in the queue.

## Design-to-Code Mapping

- **LibrarySystem:** Main controller for `startCheckout`, `borrowCopy`, `endCheckout`, `returnCopy`, `reserveTitle`, and `searchCatalog`. Gets today's date from `Clock` and coordinates domain objects. Does not calculate due dates.
- **Library:** Stores and looks up titles, members, librarians, copies, and open loans. Handles catalog search and setup.
- **Member:** Tracks its own loans and reservations. Checks eligibility (active, no overdue loans, 5-loan limit) and creates loans via `createLoan(c, today)`.
- **Loan:** Links a `Member` to a `Copy` with transaction dates. Derives the due date from `Copy.getLoanPeriodDays()`. Calculates `isOverdue()` and `wasLate()` on the fly instead of storing a flag.
- **Copy:** Tracks its status and optional `heldFor` reservation. Checks if it is available or held for the requester. Picking up a hold fulfills the reservation and sets status to `ON_LOAN`. Delegates `getLoanPeriodDays()` to `Title`.
- **Title:** Owns its copies and reservation queue. Creates reservations, picks the oldest `PENDING` reservation on return, assigns the copy, and calculates queue positions. Delegates `getLoanPeriodDays()` to `ItemType`.
- **Reservation:** Stores the member, title, request date, pickup deadline, status, and optional held copy. Enforces valid status transitions.
- **ItemType:** Sets loan periods (`BOOK = 21`, `AUDIOBOOK = 14`, `DVD = 7` days). Other enums match the DCD status names.
- **NotificationService:** Interface from the DCD. `ConsoleNotificationService` implements `notifyHoldReady(memberId, titleId)` by printing to the console.
- **Librarian:** Keeps `staffId` and `name` from the DCD. Staff workflows are not implemented.

## The Three Workflows

- **Borrow:** `LibrarySystem` finds the `Copy`. `Member` checks eligibility and creates a `Loan`. `Loan` gets the due date (`Copy` -> `Title` -> `ItemType`). `Copy` becomes `ON_LOAN`. `endCheckout` returns an unmodifiable list of the session's loans.
- **Return:** `LibrarySystem` finds and closes the `Loan`. `Title.onCopyReturned` assigns the copy to the next `PENDING` reservation, if any. `Copy` becomes `AVAILABLE` or `ON_HOLD_SHELF`, and `LibrarySystem` sends a notification via `NotificationService`.
- **Reserve:** `LibrarySystem` finds the `Member` and `Title`. `Title` checks that no copy is available, no active duplicate exists, and the member does not already have it borrowed. It creates and queues the `Reservation`, then links it to the `Member`.

## Scope & Implementation Notes

- **DCD alignment:** Public domain methods match the DCD names and types. Untyped lists use `List<Loan>` or `List<Title>`. `Clock` and `LocalDate` use `java.time`.
- **Internal code:** Extra constructors, private helpers, and package-private accessors handle details omitted from the diagram without adding public business methods. `Demo` and the test runner are only for verification.
- **Controller entry point:** Workflows enter through `LibrarySystem`, which handles preconditions (such as closing a `Loan` before calling `Title.onCopyReturned`).
- **Hold expiration:** Ready holds last 3 days (expiring the day after `holdExpiresOn`). Expired holds are refreshed lazily before borrow, return, or reserve—there is no background scheduler. Search is read-only.
- **Queue positions:** 1-based for `PENDING` reservations; `0` means `READY` or finished. Old records stay for history and are skipped during FIFO allocation.
- **Canceling holds:** Calling `cancel()` on a reservation frees a held copy immediately. The next borrow, return, or reserve assigns it to the next waiting member. A full controller-level cancel operation (UC6) is out of scope.
- **Setup & IDs:** Add a title's initial copies before calling `Library.addTitle` so global copy IDs can be checked. `Library.findCopy` also catches duplicate IDs if setup changes later.
- **Out of scope:** Full account/catalog management, persistent storage (history stays in memory on `Member`), renewals, fines, concurrency, durable notification retries, and production deployment.
- **Error handling:** Validation failures throw `IllegalArgumentException` or `IllegalStateException` with clear messages.
Files
-----
src/lms/       DCD classes and the executable Demo
test/lms/      Behavioral tests of the workflows and their rules
design/        Unmodified copies of the two supplied draw.io diagrams
run-demo.sh    Compile and run the presentation demonstration
run-tests.sh   Compile and run the tests
demo-output.txt / test-results.txt   Recorded verification output


