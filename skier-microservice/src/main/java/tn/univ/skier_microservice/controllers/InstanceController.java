package tn.univ.skier_microservice.controllers;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.InetAddress;
import java.util.Map;

/** Indique quelle instance a répondu : sert à prouver l'équilibrage de charge (GET /skier/instance). */
@RestController
@RequestMapping("/skier")
public class InstanceController {

    @Value("${server.port}")
    private String port;

    @GetMapping("/instance")
    public Map<String, String> instance() {
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            host = "inconnu";
        }
        return Map.of("service", "skier-microservice", "instance", host, "port", port);
    }
}
