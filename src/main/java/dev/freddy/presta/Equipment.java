package dev.freddy.presta;

import java.time.LocalDate;

public record Equipment(String code, String label, String borrower, LocalDate due, long version) {
    boolean onLoan() { return borrower != null; }
}
