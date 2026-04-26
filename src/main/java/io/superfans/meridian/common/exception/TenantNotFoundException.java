package io.superfans.meridian.common.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class TenantNotFoundException extends ApiException {
    public TenantNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "not_found", "Tenant not found: " + id);
    }
}