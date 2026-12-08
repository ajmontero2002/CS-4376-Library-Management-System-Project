package lms;

import java.util.Objects;

public class Librarian {
    private final String staffId;
    private final String name;

    public Librarian(String staffId, String name) {
        this.staffId = Objects.requireNonNull(staffId, "Staff ID is required");
        this.name = Objects.requireNonNull(name, "Librarian name is required");
    }
}
