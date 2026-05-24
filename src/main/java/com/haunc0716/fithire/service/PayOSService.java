package com.haunc0716.fithire.service;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.payos.PayOS;

@Service
public class PayOSService {

    @Getter
    private final PayOS payOS;

    public PayOSService(
            @Value("${app.payos.client-id}") String clientId,
            @Value("${app.payos.api-key}") String apiKey,
            @Value("${app.payos.checksum-key}") String checksumKey
    ) {
        this.payOS = new PayOS(clientId, apiKey, checksumKey);
    }
}
