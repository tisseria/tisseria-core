/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_GATEWAY_BASE_URL: string;
  readonly VITE_IAM_BASE_URL?: string;
  readonly VITE_PRODUCT_CODE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}