package lms;

public enum ItemType {
    BOOK(21), AUDIOBOOK(14), DVD(7);

    private final int loanPeriodDays;

    ItemType(int loanPeriodDays) {
        this.loanPeriodDays = loanPeriodDays;
    }

    public int getLoanPeriodDays() {
        return loanPeriodDays;
    }
}
