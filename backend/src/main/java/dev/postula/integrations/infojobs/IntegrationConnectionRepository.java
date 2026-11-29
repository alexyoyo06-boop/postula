package dev.postula.integrations.infojobs;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationConnectionRepository
        extends JpaRepository<IntegrationConnection, IntegrationConnection.Key> {

    List<IntegrationConnection> findAllByKeyProvider(String provider);
}
