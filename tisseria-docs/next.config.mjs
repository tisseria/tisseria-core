import { createMDX } from 'fumadocs-mdx/next';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const withMDX = createMDX();
const root = path.dirname(fileURLToPath(import.meta.url));

/** @type {import('next').NextConfig} */
const config = {
  reactStrictMode: true,
  outputFileTracingRoot: root,
  transpilePackages: ['redoc'],
  async redirects() {
    const relocated = [
      ['/docs/human', '/docs/playground/registration'],
      ['/docs/machine', '/docs/iam/backend/tokens'],
      ['/docs/backend', '/docs/products/spring'],
      ['/docs/iam/backend/spring', '/docs/products/spring'],
      ['/docs/register-a-product', '/docs/products/register-a-product'],
      ['/docs/terraform', '/docs/products/terraform'],
      ['/docs/modules', '/docs/iam'],
      ['/docs/iam/identity', '/docs/iam?tab=identity'],
      ['/docs/iam/access', '/docs/iam?tab=access'],
      ['/docs/modules/identity', '/docs/iam?tab=identity'],
      ['/docs/modules/identity/playground', '/docs/playground/registration'],
      ['/docs/iam/backend/playground', '/docs/playground/registration'],
      ['/docs/playground/marie-paul', '/docs/playground/registration'],
      ['/docs/iam/roles', '/docs/playground/roles'],
      ['/docs/job/playground', '/docs/playground/job'],
      ['/docs/modules/identity/reference', '/docs/iam?tab=identity'],
      ['/docs/modules/access', '/docs/iam?tab=access'],
      ['/docs/modules/access/reference', '/docs/iam?tab=access'],
      ['/docs/modules/catalog', '/docs/catalog'],
      ['/docs/modules/catalog/reference', '/docs/catalog'],
      ['/docs/getting-started', '/docs/localhost'],
    ];
    return relocated.flatMap(([source, destination]) => {
      const query = destination.includes('?') ? destination.slice(destination.indexOf('?')) : '';
      const path = query ? destination.slice(0, destination.indexOf('?')) : destination;
      return [
        { source, destination, permanent: false },
        { source: `/fr${source}`, destination: `/fr${path}${query}`, permanent: false },
      ];
    });
  },
  async headers() {
    return [
      {
        source: '/:path*',
        headers: [{ key: 'X-Robots-Tag', value: 'noindex, nofollow' }],
      },
    ];
  },
};

export default withMDX(config);
