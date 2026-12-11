// mongosh — complète uniquement les champs de profil absents ou vides sur un membership existant.
// Champs gérés : username, firstName, lastName, phoneNumber (pas d’email : il reste côté Cognito / JWT).
// Dry-run par défaut ; MEMBERSHIP_PROFILE_APPLY=1 pour écrire.
(() => {
  const filter = {
    productId: 'tisseria',
    tenantId: 'local',
    membershipId: '6d032989-133e-4f03-852f-28cdc45e4145',
  };

  /** Renseigner les valeurs à appliquer seulement là où le document n’en a pas. */
  const profile = {
    username: 'CHANGE_ME', // nom métier affiché (membershipUsername), pas le sub Cognito
    firstName: 'CHANGE_ME',
    lastName: 'CHANGE_ME',
    phoneNumber: 'CHANGE_ME', // optionnel : retirer la clé ou laisser vide pour ne pas toucher
  };

  const collection = db.getCollection('membership');
  const current = collection.findOne(filter);
  if (!current) {
    throw new Error(`Membership introuvable : ${JSON.stringify(filter)} sur ${db.getName()}`);
  }

  const desired = Object.fromEntries(
    Object.entries(profile).filter(([, value]) => typeof value === 'string' && value.trim() && value !== 'CHANGE_ME'),
  );
  if (!Object.keys(desired).length) {
    throw new Error('Renseignez profile (remplacer CHANGE_ME) avant apply');
  }

  const missing = (value) => value === undefined || value === null || (typeof value === 'string' && !value.trim());
  const toSet = Object.fromEntries(
    Object.entries(desired).filter(([key, value]) => missing(current[key])),
  );

  printjson({
    database: db.getName(),
    filter,
    mode: process.env.MEMBERSHIP_PROFILE_APPLY === '1' ? 'apply' : 'dry-run',
    existingProfile: {
      username: current.username,
      firstName: current.firstName,
      lastName: current.lastName,
      phoneNumber: current.phoneNumber,
    },
    fieldsToSet: Object.keys(toSet),
  });

  if (!Object.keys(toSet).length) {
    print('Rien à compléter (profil déjà renseigné pour les clés fournies).');
    return;
  }

  if (process.env.MEMBERSHIP_PROFILE_APPLY !== '1') return;

  const result = collection.updateOne(filter, { $set: toSet }, { upsert: false });
  if (result.matchedCount !== 1) throw new Error('Membership introuvable au moment de l’écriture');
  printjson({ modifiedCount: result.modifiedCount, updatedFields: Object.keys(toSet) });
})();