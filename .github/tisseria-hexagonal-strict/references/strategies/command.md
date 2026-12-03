# command — fiche héritée

Complément documentaire issu du squelette original. Les références normatives du Skill prévalent sur tout chemin, binding KSL, exemple historique, dépendance ou technologie incompatible. Les identifiants KSL ci-dessous sont descriptifs et ne nécessitent aucun moteur.

```text
strategy_skeleton 1.0

strategy "Command" {
  id = "command"
  family = "behavioral"
  implementation_language = "project"

  intent {
    """
    Encapsuler une requête comme objet pour paramétrer, mettre en file,
    journaliser ou annuler des opérations.
    """
  }

  applicability {
    signals = ["undo", "queue", "transaction step", "macro", "async job"]
  }

  participants {
    participant "Command" {
      kind = "contract"
      responsibility = "execute() ; optional undo()."
    }
    participant "ConcreteCommand" {
      kind = "implementation"
      multiplicity = "one_or_more"
      responsibility = "Lie Receiver et paramètres ; exécute l'action."
    }
    participant "Invoker" {
      kind = "scheduler"
      responsibility = "Déclenche Command sans connaître Receiver."
    }
    participant "Receiver" {
      kind = "domain_target"
      responsibility = "Porte la logique métier réelle."
    }
  }

  relations {
    relation "ConcreteCommand" -> "Command" { type = "implements" }
    relation "ConcreteCommand" -> "Receiver" { type = "uses" }
    relation "Invoker" -> "Command" { type = "runs" }
  }

  algorithm {
    step 1 { action = "Construire ConcreteCommand avec Receiver et args." }
    step 2 { action = "Invoker stocke ou exécute immédiatement." }
    step 3 { action = "ConcreteCommand.invoke Receiver." }
    step 4 { condition = "undo supported" action = "ConcreteCommand restaure état via Receiver." }
  }

  generation {
    required = ["Command", "ConcreteCommand", "Invoker", "Receiver"]
    optional = ["undo stack", "command history", "idempotency key"]
    forbidden = [
      "Invoker avec logique métier du Receiver",
      "undo sans snapshot ou inverse documenté",
      "Command sans paramètres immuables"
    ]
  }

  tests {
    assertion "execute" {
      verifies = "execute() produit l'effet métier attendu sur Receiver."
    }
    assertion "undo" {
      applies_when = "undo declared"
      verifies = "undo() restaure l'état ou compense l'effet."
    }
  }

  composition {
    compatible = ["Memento", "Chain of Responsibility", "TransactionalOutbox"]
  }
```
