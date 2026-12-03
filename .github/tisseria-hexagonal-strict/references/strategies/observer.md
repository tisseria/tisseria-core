# observer — fiche héritée

Complément documentaire issu du squelette original. Les références normatives du Skill prévalent sur tout chemin, binding KSL, exemple historique, dépendance ou technologie incompatible. Les identifiants KSL ci-dessous sont descriptifs et ne nécessitent aucun moteur.

```text
strategy_skeleton 1.0

strategy "Observer" {
  id = "observer"
  family = "behavioral"
  implementation_language = "project"

  intent {
    """
    Propager un changement d'état d'un sujet à des abonnés indépendants, sans
    coupler le sujet aux réactions concrètes.
    """
  }

  applicability {
    signals = ["subscription", "state change", "notification", "one-to-many"]
  }

  participants {
    participant "Subject" {
      kind = "publisher"
      responsibility = "Maintient les abonnements et publie les changements."
    }
    participant "Observer" {
      kind = "contract"
      responsibility = "Définit la notification reçue par tout abonné."
    }
    participant "ConcreteObserver" {
      kind = "subscriber"
      multiplicity = "zero_or_more"
      responsibility = "Réagit à la notification sans modifier Subject directement."
    }
    participant "Event" {
      kind = "immutable_message"
      responsibility = "Transporte le changement nécessaire, sans état mutable partagé."
    }
  }

  relations {
    relation "Subject" -> "Observer" { type = "notifies_many" }
    relation "ConcreteObserver" -> "Observer" { type = "implements" }
    relation "Subject" -> "Event" { type = "publishes" }
  }

  algorithm {
    step 1 { action = "Un Observer s'abonne ou se désabonne explicitement." }
    step 2 { action = "Subject change d'état et crée un Event." }
    step 3 { action = "Subject notifie un snapshot de ses abonnés." }
    step 4 { action = "Chaque ConcreteObserver traite Event indépendamment." }
  }

  generation {
    required = ["Subject", "Observer", "Event", "subscription lifecycle"]
    optional = ["ConcreteObserver", "error policy", "ordering policy"]
    forbidden = [
      "Référencer un ConcreteObserver depuis Subject",
      "Exposer une collection d'abonnés mutable",
      "Supposer un ordre ou une transaction sans politique explicite"
    ]
  }

  tests {
    assertion "subscription" {
      verifies = "Seuls les abonnés actifs reçoivent Event."
    }
    assertion "isolation" {
      verifies = "La réaction d'un Observer ne change pas le contrat des autres."
    }
    assertion "lifecycle" {
      verifies = "Le désabonnement empêche toute notification ultérieure."
    }
  }

  composition {
    compatible = ["Mediator", "Command", "TransactionalOutbox"]
  }
```
