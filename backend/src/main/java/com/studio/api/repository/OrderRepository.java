package com.studio.api.repository;

import com.studio.api.domain.RecordingOrder;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface OrderRepository
        extends
            JpaRepository<RecordingOrder, UUID>,
            JpaSpecificationExecutor<RecordingOrder> {
    Optional<RecordingOrder> findByCode(String code);
}
