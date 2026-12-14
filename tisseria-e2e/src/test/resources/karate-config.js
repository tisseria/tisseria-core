function fn() {
  var System = Java.type('java.lang.System');

  function setting(envName, propertyName, fallback) {
    var fromEnv = System.getenv(envName);
    if (fromEnv) return fromEnv;
    var fromProp = karate.properties[propertyName];
    if (fromProp) return fromProp;
    return fallback;
  }

  karate.configure('connectTimeout', 5000);
  karate.configure('readTimeout', 10000);
  karate.configure('logPrettyRequest', false);
  karate.configure('logPrettyResponse', false);

  return {
    baseUrl: setting('E2E_BASE_URL', 'e2e.baseUrl', 'http://localhost:8888').replace(/\/$/, ''),
    catalogUrl: setting('E2E_CATALOG_URL', 'e2e.catalogUrl', 'http://localhost:8080').replace(/\/$/, ''),
    mailUrl: setting('E2E_MAIL_URL', 'e2e.mailUrl', 'http://localhost:8025').replace(/\/$/, ''),
    flociUrl: setting('E2E_FLOCI_URL', 'e2e.flociUrl', 'http://localhost:4566').replace(/\/$/, ''),
    fixturesDir: setting('E2E_FIXTURES', 'e2e.fixtures', '../tisseria-docs/fixtures/identity'),
    catalogFixturesDir: setting('E2E_CATALOG_FIXTURES', 'e2e.catalogFixtures', '../tisseria-docs/fixtures/catalog')
  };
}
