@ignore
Feature: Une étape de fixture d'identité

  Scenario:
    * def password = karate.properties['e2e.password'] || Java.type('java.lang.System').getenv('E2E_PASSWORD') || ''
    * def Fixtures = Java.type('com.tisseria.e2e.Fixtures')
    * def Mailbox = Java.type('com.tisseria.e2e.Mailbox')
    * eval if (step.clock) Fixtures.pause(step.clock)
    * copy body = step.request.body || {}
    * copy hdrs = step.request.headers || {}
    * eval
    """
    if (Fixtures.wants(step.secrets, 'password')) {
      if (!password) karate.fail('E2E_PASSWORD est requis');
      body.password = password;
    }
    if (step.fill) body.code = step.fill;
    if (step.request.body && step.request.body.username) state.username = step.request.body.username;
    if (step.request.path.indexOf('{challengeId}') >= 0 && !state.challengeId) {
      karate.fail('challengeId absent de la réponse précédente');
    }
    if (step.request.path.indexOf('{tenantId}') >= 0 && !state.tenantId) {
      karate.fail('tenantId absent de la réponse précédente');
    }
    if (step.mail) {
      body[step.mail] = Mailbox.code(mailUrl, flociUrl, state.username, state.since);
    }
    if (state.accessToken && !hdrs.Authorization && !hdrs.authorization) {
      hdrs.Authorization = 'Bearer ' + state.accessToken;
    }
    if (state.tenantId && !hdrs['X-Tisseria-Tenant-Id']) {
      hdrs['X-Tisseria-Tenant-Id'] = state.tenantId;
    }
    """
    * def resolved = step.request.path.split('{challengeId}').join(state.challengeId).split('{tenantId}').join(state.tenantId)
    * def endpoint = step.request.base == 'catalog' ? catalogUrl : baseUrl
    Given url endpoint + resolved
    And headers hdrs
    And request body
    When method step.request.method
    * match responseStatus == step.status
    * eval if (step.response) karate.call('classpath:com/tisseria/e2e/assert-body.feature', { actual: response, expected: step.response })
    * eval if (response && response.challenge && response.challenge.id) state.challengeId = response.challenge.id
    * eval if (response && response.accessToken) state.accessToken = response.accessToken
    * eval if (response && response.tenantId) state.tenantId = response.tenantId
    * eval if (response && response.context && response.context.tenantId) state.tenantId = response.context.tenantId
