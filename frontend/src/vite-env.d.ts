/// <reference types="vite/client" />

interface ImportMetaEnv {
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
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
