package dev.learning.orders;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

@RestController
public class OrderController {
    private final RestClient greetingClient;

    public OrderController(RestClient.Builder builder,
                           @Value("${greeting-service.url}") String greetingServiceUrl) {
        // Spring's configured builder instruments this call and propagates trace context.
        this.greetingClient = builder.baseUrl(greetingServiceUrl).build();
    }

    @GetMapping("/order/{id}")
    public String getOrder(@PathVariable String id,
                           @RequestParam(defaultValue = "learner") String name) {
        String greeting = greetingClient.get()
                .uri("/greeting/{name}", name)
                .retrieve()
                .body(String.class);
        return "Order " + id + " processed. " + greeting;
    }
}
