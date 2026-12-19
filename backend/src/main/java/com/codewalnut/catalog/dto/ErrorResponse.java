package com.codewalnut.catalog.dto;

public record ErrorResponse(
    int status,
    String error,
    String message
) {
}
