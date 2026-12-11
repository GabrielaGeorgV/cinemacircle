package bg.cinemacircle.exception;

public class InvalidRequestException
        extends IllegalArgumentException {

    public InvalidRequestException(String message) {
        super(message);
    }
}