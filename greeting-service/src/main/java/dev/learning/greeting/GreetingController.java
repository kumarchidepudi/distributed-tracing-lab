package dev.learning.greeting;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class GreetingController {
    @GetMapping("/greeting/{name}")
    public String greet(@PathVariable String name) {
        // A controlled failure lets us learn how the Collector keeps error traces.
        if ("fail".equalsIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Demo failure");
        }
        return "Hello, " + name + "!";
    }
}
