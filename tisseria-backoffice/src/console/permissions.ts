// Codes from tisseria-security-catalog (administration module). The backend remains the authority;
// the console only uses them to avoid offering actions that IAM would refuse.
export const perm = {
  productsManage: 'products-manage',
  membershipsRead: 'memberships-read',
  membershipsCreate: 'memberships-create',
  membershipsSuspend: 'memberships-suspend',
  membershipsActivate: 'memberships-activate',
  membershipsRemove: 'memberships-remove',
  membershipsEdit: 'memberships-edit',
  membershipRolesEdit: 'membership-roles-edit',
  rolesRead: 'roles-read',
  rolesCreate: 'roles-create',
  rolesEdit: 'roles-edit',
  grantsGlobalManage: 'cross-product-global-grants-manage',
  grantsTenantManage: 'cross-product-tenant-grants-manage',
  collaboratorsCreate: 'collaborators-create',
  collaboratorsInvitationResend: 'collaborators-invitation-resend',
} as const;

export function notificationsEnabled(): boolean {
  return process.env.NEXT_PUBLIC_NOTIFICATIONS_ENABLED === 'true';
}

export type PermissionCode = (typeof perm)[keyof typeof perm];
