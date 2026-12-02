/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** `local` in the local edition: no sign-in, the token comes with the address of the page (`#token=…`). */
  readonly VITE_AUTH_MODE?: string;
  readonly VITE_OIDC_AUTHORITY: string;
  readonly VITE_OIDC_CLIENT_ID: string;
  readonly VITE_ANDY_CORE_URL: string;
  readonly VITE_ANDY_TASK_URL: string;
  readonly VITE_ANDY_ALERT_URL: string;
  readonly VITE_ANDY_NOTE_URL: string;
  readonly VITE_ANDY_APPOINTMENT_URL: string;
  readonly VITE_ANDY_PROJECT_URL: string;
  readonly VITE_ANDY_KAFKA_URL: string;
  readonly VITE_ANDY_GRAPH_URL: string;
  readonly VITE_ANDY_MAIL_URL: string;
  readonly VITE_ANDY_ASK_URL: string;
  readonly VITE_ANDY_INVOICE_URL: string;
  readonly VITE_ANDY_CONTRACT_URL: string;
  readonly VITE_ANDY_SHOPPING_URL: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
