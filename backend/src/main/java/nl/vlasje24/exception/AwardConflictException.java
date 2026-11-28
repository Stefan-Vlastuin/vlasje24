package nl.vlasje24.exception;

public class AwardConflictException extends RuntimeException {

    public AwardConflictException() {
        super("Er bestaat al een award met deze naam in dit jaar");
    }
}
