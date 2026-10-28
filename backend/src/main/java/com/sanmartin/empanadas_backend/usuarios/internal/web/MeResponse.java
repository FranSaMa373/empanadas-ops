package com.sanmartin.empanadas_backend.usuarios.internal.web;
import com.sanmartin.empanadas_backend.usuarios.Rol;

public record MeResponse(String nombre, String email, Rol rol) { }
