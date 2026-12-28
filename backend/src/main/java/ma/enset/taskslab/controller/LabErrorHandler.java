package ma.enset.taskslab.controller;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class LabErrorHandler {
    // VULN-08 : divulgation de la stack trace dans une réponse HTTP.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> expose(Exception exception) {
        StringWriter trace = new StringWriter();
        exception.printStackTrace(new PrintWriter(trace));
        HttpStatusCode status = exception instanceof ResponseStatusException response
            ? response.getStatusCode() : HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status)
            .body(Map.of("error", exception.toString(), "stackTrace", trace.toString()));
    }
}
