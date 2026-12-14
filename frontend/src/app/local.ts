/**
 * The shop's identity, per installation (S2): `VITE_NOMBRE_LOCAL` at build time. vite.config.ts
 * fills in the default ("La Casa de las Empanadas") when the variable is unset, so this is always a
 * name; index.html gets the same value through %VITE_NOMBRE_LOCAL%.
 */
export const NOMBRE_LOCAL: string = import.meta.env.VITE_NOMBRE_LOCAL
