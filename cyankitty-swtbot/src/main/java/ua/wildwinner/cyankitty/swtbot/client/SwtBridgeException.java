package ua.wildwinner.cyankitty.swtbot.client;

/** The bridge refused a request or could not be reached. */
public class SwtBridgeException extends RuntimeException {

    public SwtBridgeException(String message) {
        super(message);
    }

    public SwtBridgeException(String message, Throwable cause) {
        super(message, cause);
    }
}
