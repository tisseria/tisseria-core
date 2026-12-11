// mongosh: provide MEMBERSHIP_PROFILE_JSON and choose the IAM database in the connection URI.
// Dry-run by default; set MEMBERSHIP_PROFILE_APPLY=1 to write.
(() => {
  const config = JSON.parse(process.env.MEMBERSHIP_PROFILE_JSON || '{}');
  function required(key) {
    if (typeof config[key] !== 'string' || !config[key].trim()) {
      throw new Error(`${key} must be a non-empty string`);
    }
    return config[key].trim();
  }
  const filter = {
    productId: required('productId').toLowerCase(),
    tenantId: required('tenantId'),
    membershipId: required('membershipId'),
  };
  const desired = {
    username: required('username'),
    firstName: required('firstName'),
    lastName: required('lastName'),
  };
  if ('phoneNumber' in config) desired.phoneNumber = required('phoneNumber');
  const collection = db.getCollection('membership');
  const current = collection.findOne(filter, Object.fromEntries(Object.keys(desired).map(key => [key, 1])));
  if (!current) throw new Error('Membership not found in the selected database and context');
  const changes = Object.fromEntries(Object.entries(desired).filter(([key, value]) => current[key] !== value));
  const keys = Object.keys(changes);
  const apply = process.env.MEMBERSHIP_PROFILE_APPLY === '1';
  printjson({ database: db.getName(), mode: apply ? 'apply' : 'dry-run', fieldsToUpdate: keys });
  if (!apply || !keys.length) return;
  const expected = Object.fromEntries(keys.map(key => [
    key, current[key] === undefined ? { $exists: false } : { $eq: current[key] },
  ]));
  const result = collection.updateOne({ ...filter, _id: current._id, ...expected }, { $set: changes });
  if (result.matchedCount !== 1) throw new Error('Membership changed concurrently; rerun dry-run');
  printjson({ modifiedCount: result.modifiedCount, updatedFields: keys });
})();
