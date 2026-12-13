/// <reference types="vite/client" />

/** The package version, set in vite.config.ts: a new version drops the saved query cache (buster). */
declare const __VERSION_APP__: string

interface ImportMetaEnv {
  /** "true" builds the demo login panel (S5); any other value or unset leaves the login as is. */
  readonly VITE_DEMO_MODE?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
