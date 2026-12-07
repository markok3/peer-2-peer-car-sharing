package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.model.ProcessedGatewayEvent;
import org.springframework.data.repository.Repository;

public interface ProcessedGatewayEventRepository extends Repository<ProcessedGatewayEvent, String> {

    ProcessedGatewayEvent save(ProcessedGatewayEvent event);

    boolean existsById(String id);
}
