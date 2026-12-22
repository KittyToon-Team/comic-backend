package org.example.comicbackend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "wallet.topup")
public class TopupPackageProperties {

    private List<TopupPackageConfig> packages = new ArrayList<>();

    public Optional<TopupPackageConfig> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return packages.stream()
                .filter(p -> id.equals(p.getId()))
                .findFirst();
    }

    @Getter
    @Setter
    public static class TopupPackageConfig {
        private String id;
        private String name;
        private int amountVnd;
        private int points;
    }
}
