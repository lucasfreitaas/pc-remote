package com.lucas.pcremote;

import java.io.UncheckedIOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class RemoteController {

    record MoveRequest(int dx, int dy) {
    }

    record ClickRequest(String button) {
    }

    record ScrollRequest(int amount) {
    }

    record KeyRequest(String combo) {
    }

    record TextRequest(String text, boolean enter) {
    }

    record OpenRequest(String url) {
    }

    private final ControlService control;

    RemoteController(ControlService control) {
        this.control = control;
    }

    /** Usado pela página para validar o PIN. */
    @GetMapping("/ping")
    ResponseEntity<Void> ping() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mouse/move")
    ResponseEntity<Void> move(@RequestBody MoveRequest r) {
        control.moveMouse(r.dx(), r.dy());
        return ok();
    }

    @PostMapping("/mouse/click")
    ResponseEntity<Void> click(@RequestBody ClickRequest r) {
        control.click(r.button());
        return ok();
    }

    @PostMapping("/mouse/scroll")
    ResponseEntity<Void> scroll(@RequestBody ScrollRequest r) {
        control.scroll(r.amount());
        return ok();
    }

    @PostMapping("/key")
    ResponseEntity<Void> key(@RequestBody KeyRequest r) {
        control.key(r.combo());
        return ok();
    }

    @PostMapping("/text")
    ResponseEntity<Void> text(@RequestBody TextRequest r) {
        control.text(r.text(), r.enter());
        return ok();
    }

    @PostMapping("/media/{action}")
    ResponseEntity<Void> media(@PathVariable String action) {
        control.media(action);
        return ok();
    }

    @PostMapping("/open")
    ResponseEntity<Void> open(@RequestBody OpenRequest r) {
        control.open(r.url());
        return ok();
    }

    @PostMapping("/power/{action}")
    ResponseEntity<Void> power(@PathVariable String action) {
        control.power(action);
        return ok();
    }

    private static ResponseEntity<Void> ok() {
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }

    @ExceptionHandler({IllegalStateException.class, UncheckedIOException.class})
    ResponseEntity<String> failure(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
    }
}
