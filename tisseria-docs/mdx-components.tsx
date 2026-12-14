import { ApiReference } from '@/components/api-reference';
import { AuthPlayground } from '@/components/auth-playground';
import { BackendTabs } from '@/components/backend-tabs';
import { CodeTabs } from '@/components/code-tabs';
import { EndpointBrowser } from '@/components/endpoint-browser';
import { IamPlayground } from '@/components/iam-playground';
import { InvalidationPlayground } from '@/components/invalidation-playground';
import { RolesPlayground } from '@/components/roles-playground';
import { ProductAccessPlayground } from '@/components/product-access-playground';
import { CatalogPlayground } from '@/components/catalog-playground';
import { JobPlayground } from '@/components/job-playground';
import defaultMdxComponents from 'fumadocs-ui/mdx';
import type { MDXComponents } from 'mdx/types';

export function getMDXComponents(components?: MDXComponents): MDXComponents {
  return {
    ...defaultMdxComponents,
    ApiReference,
    AuthPlayground,
    BackendTabs,
    CodeTabs,
    EndpointBrowser,
    IamPlayground,
    InvalidationPlayground,
    RolesPlayground,
    ProductAccessPlayground,
    CatalogPlayground,
    JobPlayground,
    ...components,
  };
}
