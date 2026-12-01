package com.sanmartin.empanadas_backend.usuarios;

/**
 * A user's access changed (deactivated, role changed, password changed or reset): their sessions are closed
 * and anything kept open for them (the live board's streams) must close too. Published inside the
 * transaction; listen after the commit.
 *
 * @param email       the user's login (the session principal name)
 * @param salvoSesion the session id that stays open (the one that changed its own password), or null
 */
public record SesionesRevocadas(String email, String salvoSesion) { }
