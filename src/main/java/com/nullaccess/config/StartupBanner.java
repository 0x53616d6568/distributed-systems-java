package com.nullaccess.config;

import com.nullaccess.question.QuestionRepository;
import com.nullaccess.web.LanAddressService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class StartupBanner {

    private static final Logger log = LoggerFactory.getLogger(StartupBanner.class);

    private final QuestionRepository repository;
    private final int port;

    public StartupBanner(QuestionRepository repository, @Value("${server.port:8080}") int port) {
        this.repository = repository;
        this.port = port;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        List<Map<String, String>> addresses = LanAddressService.addresses(port);
        String lan = addresses.isEmpty() ? "http://localhost:" + port : addresses.get(0).get("url");
        log.info("""

                ============================================================
                  NULL//ACCESS server started
                  Local URL: http://localhost:{}
                  LAN URL:   {}
                  Mode:      LAN-only  |  Questions: {}  |  Modules: {}
                  Firewall:  allow inbound TCP {} on the local network only
                ============================================================
                """, port, lan, repository.size(), repository.curriculum().modules().size(), port);
    }
}
