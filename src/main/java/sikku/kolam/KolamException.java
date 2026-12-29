package sikku.kolam;

/** Something about the kolam itself is wrong. The message is written to be shown to the person drawing it. */
public class KolamException extends RuntimeException {
    public KolamException(String message) {
        super(message);
    }
}
