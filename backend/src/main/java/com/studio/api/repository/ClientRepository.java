package com.studio.api.repository;

import com.studio.api.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface ClientRepository extends JpaRepository<Client,Integer> {
    Optional<Client> findByUuid(UUID uuid);
    List<Client> findAllByOrderByFullNameAscIdAsc();
}
