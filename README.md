# Library Management System: Partial Java Implementation

CS 4376 Object-Oriented Design final project.

## Purpose

This project demonstrates three use cases using the classes, public operations and associations from our design class diagram (`design/dcd.drawio`):

- **UC1** Borrow Item
- **UC2** Return Item
- **UC3** Reserve Item

All data is stored in memory. No GUI, database, network access, external Java libraries or build tool is needed.

## Requirements and running

Use JDK 17 or later. Java 21 was used for verification.

**Mac/Linux**, from the project folder:

```
sh run-demo.sh
sh run-tests.sh
```

**Windows or any terminal**, from the project folder:

```
mkdir out
javac --release 17 -d out src/lms/*.java
java -cp out lms.Demo
```

To run the tests manually:

```
javac --release 17 -d out src/lms/*.java test/lms/*.java
java -cp out lms.LibrarySystemTest
```

The tests throw `AssertionError` on failure, so they do not depend on enabling Java's `-ea` option.

In VS Code, open the project folder, open `src/lms/Demo.java` and run its `main` method, or use the terminal commands above. A Java extension is optional when using the terminal.

The demonstration uses a fixed clock starting on 2026-11-30, so the dates and output are the same every time. A real deployment could instead supply `Clock.systemDefaultZone()` to the `LibrarySystem` constructor.

## What the demonstration shows

1. Alice borrows the only copy of a book. A Loan and due date are recorded.
2. Bob and Carol reserve the unavailable title, in that order.
3. Alice returns the copy. Bob's reservation becomes READY, the copy becomes ON_HOLD_SHELF, and `ConsoleNotificationService` prints a pickup notification.
4. Carol cannot borrow Bob's held copy.
5. Bob picks it up. His reservation becomes FULFILLED, its hold links are cleared, and his new Loan is recorded. Carol remains in the queue.

## Project structure

| Path | Contents |
|---|---|
| `src/lms/` | DCD classes and the executable `Demo` |
| `test/lms/` | Behavioral tests of the workflows and their rules |
| `design/` | Unmodified copies of the two supplied draw.io diagrams |
| `run-demo.sh` | Compiles and runs the demonstration |
| `run-tests.sh` | Compiles and runs the tests |
| `demo-output.txt`, `test-results.txt` | Recorded verification output |
| `dcd-api-check.txt` | Check that the public methods match the DCD |

## Design-to-Code Mapping

- **LibrarySystem:** Main controller for `startCheckout`, `borrowCopy`, `endCheckout`, `returnCopy`, `reserveTitle` and `searchCatalog`. Gets today's date from `Clock` and coordinates domain objects. Does not calculate due dates.
- **Library:** Stores and looks up titles, members, librarians, copies and open loans. Handles catalog search and setup.
- **Member:** Tracks its own loans and reservations. Checks eligibility (active, no overdue loans, 5-loan limit) and creates loans via `createLoan(c, today)`.
- **Loan:** Links a `Member` to a `Copy` with transaction dates. Derives the due date from `Copy.getLoanPeriodDays()`. Calculates `isOverdue()` and `wasLate()` on the fly instead of storing a flag.
- **Copy:** Tracks its status and optional `heldFor` reservation. Checks if it is available or held for the requester. Picking up a hold fulfills the reservation and sets status to `ON_LOAN`. Delegates `getLoanPeriodDays()` to `Title`.
- **Title:** Owns its copies and reservation queue. Creates reservations, picks the oldest `PENDING` reservation on return, assigns the copy and calculates queue positions. Delegates `getLoanPeriodDays()` to `ItemType`.
- **Reservation:** Stores the member, title, request date, pickup deadline, status and optional held copy. Enforces valid status transitions.
- **ItemType:** Sets loan periods (`BOOK` = 21, `AUDIOBOOK` = 14, `DVD` = 7 days). The other enums match the DCD status names.
- **NotificationService:** Interface from the DCD. `ConsoleNotificationService` implements `notifyHoldReady(memberId, titleId)` by printing to the console.
- **Librarian:** Keeps `staffId` and `name` from the DCD. Staff workflows are not implemented.

## The Three Workflows

- **Borrow:** `LibrarySystem` finds the `Copy`. `Member` checks eligibility and creates a `Loan`. `Loan` gets the due date (`Copy` -> `Title` -> `ItemType`). `Copy` becomes `ON_LOAN`. `endCheckout` returns an unmodifiable list of the session's loans.
- **Return:** `LibrarySystem` finds and closes the `Loan`. `Title.onCopyReturned` assigns the copy to the next `PENDING` reservation, if any. `Copy` becomes `AVAILABLE` or `ON_HOLD_SHELF`, and `LibrarySystem` sends a notification via `NotificationService`.
- **Reserve:** `LibrarySystem` finds the `Member` and `Title`. `Title` checks that no copy is available, no active duplicate exists and the member does not already have it borrowed. It creates and queues the `Reservation`, then links it to the `Member`.

## Scope and Implementation Notes

- **DCD alignment:** Public domain methods match the DCD names and types. Untyped lists use `List<Loan>` or `List<Title>`. `Clock` and `LocalDate` use `java.time`.
- **Internal code:** Extra constructors, private helpers and package-private accessors handle details omitted from the diagram without adding public business methods. `Demo` and the test runner are only for verification.
- **Controller entry point:** Workflows enter through `LibrarySystem`, which handles preconditions (such as closing a `Loan` before calling `Title.onCopyReturned`).
- **Hold expiration:** Ready holds last 3 days (expiring the day after `holdExpiresOn`). Expired holds are refreshed lazily before borrow, return or reserve. There is no background scheduler. Search is read-only.
- **Queue positions:** 1-based for `PENDING` reservations. `0` means `READY` or finished. Old records stay for history and are skipped during FIFO allocation.
- **Canceling holds:** Calling `cancel()` on a reservation frees a held copy immediately. The next borrow, return or reserve assigns it to the next waiting member. A full controller-level cancel operation (UC6) is out of scope.
- **Setup and IDs:** Add a title's initial copies before calling `Library.addTitle` so global copy IDs can be checked. `Library.findCopy` also catches duplicate IDs if setup changes later.
- **Out of scope:** Full account and catalog management, persistent storage (history stays in memory on `Member`), renewals, fines, concurrency, durable notification retries and production deployment.
- **Error handling:** Validation failures throw `IllegalArgumentException` or `IllegalStateException` with clear messages.
