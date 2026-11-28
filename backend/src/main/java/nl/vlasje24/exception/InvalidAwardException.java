package nl.vlasje24.exception;

public class InvalidAwardException extends RuntimeException {

    public InvalidAwardException(String message) {
        super(message);
    }
}
