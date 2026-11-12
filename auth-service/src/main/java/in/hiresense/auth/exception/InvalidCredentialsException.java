package in.hiresense.auth.exception;

/**
 * Thrown when login credentials are invalid or the account is blocked.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid credentials or account is blocked");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
