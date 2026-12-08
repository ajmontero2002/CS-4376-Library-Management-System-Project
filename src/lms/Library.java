package lms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Library {
    private final List<Title> titles = new ArrayList<>();
    private final List<Member> members = new ArrayList<>();
    private final List<Librarian> librarians;

    public Library() {
        this(List.of());
    }

    public Library(List<Librarian> librarians) {
        this.librarians = new ArrayList<>(Objects.requireNonNull(librarians));
    }

    public Member findMember(String memberId) {
        return members.stream().filter(m -> m.memberId().equals(memberId)).findFirst().orElse(null);
    }

    public Title findTitle(String titleId) {
        return titles.stream().filter(t -> t.titleId().equals(titleId)).findFirst().orElse(null);
    }

    public Copy findCopy(String copyId) {
        Copy found = null;
        for (Title t : titles) {
            Copy c = t.findCopy(copyId);
            if (c != null) {
                if (found != null) {
                    throw new IllegalStateException("Copy ID is not unique in the catalog: " + copyId);
                }
                found = c;
            }
        }
        return found;
    }

    public Loan findOpenLoan(String copyId) {
        Copy c = findCopy(copyId);
        if (c == null) {
            return null;
        }
        for (Member m : members) {
            Loan loan = m.findOpenLoan(c);
            if (loan != null) {
                return loan;
            }
        }
        return null;
    }

    public List<Title> searchTitles(String terms, ItemType type) {
        if (terms == null || terms.isBlank()) {
            throw new IllegalArgumentException("Enter at least one search term");
        }
        return titles.stream().filter(t -> t.matches(terms, type)).toList();
    }

    public void addTitle(Title t) {
        Objects.requireNonNull(t);
        if (findTitle(t.titleId()) != null) {
            throw new IllegalArgumentException("Duplicate title ID: " + t.titleId());
        }
        for (Copy c : t.copies()) {
            if (findCopy(c.copyId()) != null) {
                throw new IllegalArgumentException("Duplicate copy ID: " + c.copyId());
            }
        }
        titles.add(t);
    }

    public void registerMember(Member m) {
        Objects.requireNonNull(m);
        if (findMember(m.memberId()) != null) {
            throw new IllegalArgumentException("Duplicate member ID: " + m.memberId());
        }
        members.add(m);
    }

    List<Reservation> refreshHolds(LocalDate today) {
        List<Reservation> newlyReady = new ArrayList<>();
        for (Title t : titles) {
            newlyReady.addAll(t.refreshHolds(today));
        }
        return newlyReady;
    }
}
