# memento — fiche héritée

Complément documentaire issu du squelette original. Les références normatives du Skill prévalent sur tout chemin, binding KSL, exemple historique, dépendance ou technologie incompatible. Les identifiants KSL ci-dessous sont descriptifs et ne nécessitent aucun moteur.

```text
strategy_skeleton 1.0

strategy "Memento" {
  id = "memento"
  family = "behavioral"
  implementation_language = "project"

  intent {
    """
    Capturer et externaliser l'état interne d'un objet sans violer
    l'encapsulation, pour restauration ultérieure (undo, snapshot).
    """
  }

  applicability {
    signals = ["undo", "snapshot", "checkpoint", "restore state"]
  }

  participants {
    participant "Originator" {
      kind = "state_owner"
      responsibility = "Crée Memento depuis son état ; restore(Memento)."
    }
    participant "Memento" {
      kind = "snapshot"
      responsibility = "Stocke l'état ; opaque pour Caretaker."
    }
    participant "Caretaker" {
      kind = "history"
      responsibility = "Stocke des Memento sans les inspecter."
    }
  }

  relations {
    relation "Originator" -> "Memento" { type = "creates_and_reads" }
    relation "Caretaker" -> "Memento" { type = "stores_opaque" }
    relation "Caretaker" -> "Originator" { type = "triggers_restore" }
  }

  generation {
    required = ["Originator", "Memento", "Caretaker"]
    optional = ["bounded stack", "immutable memento"]
    forbidden = [
      "Caretaker qui mute Memento",
      "Memento public avec setters larges",
      "Restore sans validation de version/schema"
    ]
  }

  tests {
    assertion "round-trip" {
      verifies = "save puis restore reproduit l'état observable."
    }
    assertion "encapsulation" {
      verifies = "Caretaker n'accède pas aux champs internes de Memento."
    }
  }

  composition {
    compatible = ["Command", "Prototype"]
  }
```
