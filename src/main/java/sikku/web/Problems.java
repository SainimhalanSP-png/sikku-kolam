package sikku.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import sikku.kolam.KolamException;

/** Turns exceptions from the API into a sentence the page can show. */
@RestControllerAdvice(annotations = org.springframework.web.bind.annotation.RestController.class)
class Problems {

    record Problem(String message) {}

    private static final Logger log = LoggerFactory.getLogger(Problems.class);

    @ExceptionHandler
    ResponseEntity<Problem> refused(Refused e) {
        return ResponseEntity.status(e.status()).body(new Problem(e.getMessage()));
    }

    @ExceptionHandler
    ResponseEntity<Problem> kolam(KolamException e) {
        return ResponseEntity.badRequest().body(new Problem(e.getMessage()));
    }

    @ExceptionHandler
    ResponseEntity<Problem> tooBig(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(new Problem("That picture is larger than 6 MB. Try a smaller one."));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<Problem> unreadable(Exception e) {
        return ResponseEntity.badRequest().body(new Problem("Part of that request was missing or could not be read."));
    }

    @ExceptionHandler
    ResponseEntity<Problem> other(Exception e) {
        log.error("Unexpected problem", e);
        return ResponseEntity.internalServerError()
                .body(new Problem("Something went wrong on the server, and nothing was saved. Try again."));
    }
}
