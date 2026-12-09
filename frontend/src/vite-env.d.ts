/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** `local` in the local edition: no sign-in, the token comes with the address of the page (`#token=…`). */
  readonly VITE_AUTH_MODE?: string;
  readonly VITE_OIDC_AUTHORITY: string;
  readonly VITE_OIDC_CLIENT_ID: string;
  /** The service `andy` (version 1): the tenants and, below `/t/{tenantId}`, everything of a tenant. */
  readonly VITE_ANDY_URL: string;
  readonly VITE_ANDY_CORE_URL: string;
  readonly VITE_ANDY_TASK_URL: string;
  readonly VITE_ANDY_ALERT_URL: string;
  readonly VITE_ANDY_NOTE_URL: string;
  readonly VITE_ANDY_APPOINTMENT_URL: string;
  readonly VITE_ANDY_PROJECT_URL: string;
  readonly VITE_ANDY_KAFKA_URL: string;
  readonly VITE_ANDY_GRAPH_URL: string;
  readonly VITE_ANDY_MAIL_URL: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
