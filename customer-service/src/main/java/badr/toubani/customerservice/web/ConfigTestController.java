package badr.toubani.customerservice.web;

import badr.toubani.customerservice.config.GlobalConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RefreshScope
public class ConfigTestController {
    @Value("${customer.params.x}")
    private int x;
    @Value("${customer.params.y}")
    private int y;
    private final GlobalConfig globalConfig;

    public ConfigTestController(GlobalConfig globalConfig) {
        this.globalConfig = globalConfig;
    }

    @GetMapping("/testConfig")
    public Map<String, Integer> configTest() {
        return Map.of("p1", globalConfig.getP1(), "p2", globalConfig.getP2(), "x", x, "y", y);
    }
}
