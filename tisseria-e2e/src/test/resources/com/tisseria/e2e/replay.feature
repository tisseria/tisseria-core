@iam
Feature: Rejoue les fixtures d'identité contre la passerelle

  @setup
  Scenario:
    * def files = Java.type('com.tisseria.e2e.Fixtures').list(fixturesDir)

  Scenario Outline: <name>
    * def fixture = read('file:' + path)
    * def steps = fixture.steps ? fixture.steps : [fixture]
    * def state = { challengeId: null, username: null, since: Java.type('java.lang.System').currentTimeMillis() }
    * eval
    """
    for (var i = 0; i < steps.length; i++) {
      var played = karate.call('classpath:com/tisseria/e2e/step.feature', { step: steps[i], state: state });
      state = played.state;
    }
    """

    Examples:
      | karate.setup().files |
