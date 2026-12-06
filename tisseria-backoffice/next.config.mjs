import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));
const gateway = process.env.NEXT_PUBLIC_GATEWAY_BASE_URL || process.env.VITE_GATEWAY_BASE_URL || '';
const productCode = process.env.NEXT_PUBLIC_PRODUCT_CODE || process.env.VITE_PRODUCT_CODE || 'tisseria';
const tenantId = process.env.NEXT_PUBLIC_DEFAULT_TENANT_ID || process.env.VITE_DEFAULT_TENANT_ID || 'local';

/** @type {import('next').NextConfig} */
const nextConfig = {
  outputFileTracingRoot: root,
  env: {
    NEXT_PUBLIC_GATEWAY_BASE_URL: gateway,
    NEXT_PUBLIC_PRODUCT_CODE: productCode,
    NEXT_PUBLIC_DEFAULT_TENANT_ID: tenantId,
  },
};

export default nextConfig;
