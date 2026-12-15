package com.studio.api.repository;

import com.studio.api.domain.StudioClient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StudioClientRepository extends JpaRepository<StudioClient, Integer> {
    List<StudioClient> findAllByOrderByFullNameAscIdAsc();
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<StudioClient> findLockedById(Integer id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
    java.util.Optional<StudioClient> findByIdAndActiveTrue(Integer id);
}
