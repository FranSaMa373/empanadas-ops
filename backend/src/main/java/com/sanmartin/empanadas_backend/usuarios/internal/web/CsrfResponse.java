package com.sanmartin.empanadas_backend.usuarios.internal.web;

public record CsrfResponse(String token, String headerName) { }
