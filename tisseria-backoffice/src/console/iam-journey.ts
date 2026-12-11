import { activeService } from '@/src/components/services';
import { perm, type PermissionCode } from './permissions';

export function iamWorkspaceHome(): string {
  return '/iam';
}

export function consoleHomeForPath(pathname: string): string {
  return activeService(pathname) ? iamWorkspaceHome() : '/';
}

export function canAdministerGrants(can: (code: PermissionCode) => boolean): boolean {
  return can(perm.grantsTenantManage) || can(perm.grantsGlobalManage);
}

export function canAdministerIam(can: (code: PermissionCode) => boolean): boolean {
  return can(perm.membershipsRead) || can(perm.rolesRead) || canAdministerGrants(can);
}