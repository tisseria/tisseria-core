# hexagonal — fiche héritée

Complément documentaire issu du squelette original. Les références normatives du Skill prévalent sur tout chemin, binding KSL, exemple historique, dépendance ou technologie incompatible. Les identifiants KSL ci-dessous sont descriptifs et ne nécessitent aucun moteur.

```text
strategy_skeleton 1.0

strategy "Hexagonal" {
  id = "hexagonal"
  family = "architecture"
  implementation_language = "project"


  intent {
    """
    Organiser chaque capacité métier autour du domaine, de ports entrants API et
    de ports sortants SPI. Les infrastructures primary et secondary dépendent
    des ports ; le workflow métier ne dépend jamais d'un adapter concret.
    """
  }

  applicability {
    signals = ["code", "domain", "api", "persistence", "integration"]
  }

  language_binding {
    source_language = "project.stack.runtime"
    execution_model = "project.stack.execution"
    framework = "project.stack.framework"
    rule = "Les noms de rôles et les dépendances restent identiques quel que soit le langage."
  }

  layout {
    root = "<source-root>/<base-package>"

    package "domain.model.<feature>" {
      role = "Entités, états et comportement métier."
    }
    package "domain.<feature>" {
      role = "Ports entrants exposant les cas d'usage. Pas de segment api."
    }
    package "application.workflow.<feature>" {
      role = "Services applicatifs implémentant les ports entrants."
    }
    package "domain.spi" {
      role = "Ports sortants : persistence et systèmes externes. Signatures en modèle SPI uniquement."
    }
    package "domain.spi.<feature>" {
      role = "Modèles du port sortant. Aucun import de domain.model, aucune annotation de persistence."
    }
    package "domain.validator" {
      role = "Validations métier appelées avant mutation ou effet externe."
    }
    package "domain.converter.<feature>" {
      role = "Conversion des modèles domaine vers réponses."
    }
    package "domain.mapper" {
      role = "Mapping structurel synchrone et sans orchestration."
    }
    package "domain.mapper.<feature>" {
      role = "Extensions Kotlin .toDomain() : modèle SPI vers modèle domaine. Seul ce package importe les deux."
    }
    package "infra.primary.rest" {
      role = "Adapters entrants REST ; délégation exclusive aux API."
    }
    package "infra.primary.rest.dto.<feature>" {
      role = "Contrats de requête et réponse de l'adapter REST."
    }
    package "infra.secondary.<technology>" {
      role = "Adapters sortants implémentant les SPI."
    }
    package "infra.secondary.<technology>.repository" {
      role = "Contrats techniques du framework de persistence."
    }
  }

  participants {
    participant "DomainModel" {
      path = "domain.model.<feature>.<Entity>"
      kind = "domain"
      multiplicity = "one_or_more"
      responsibility = "Porter l'état et les transitions métier."
    }
    participant "InboundApi" {
      path = "domain.<feature>.<Feature>Api"
      kind = "input_port"
      responsibility = "Déclarer les opérations consommées par les adapters primary. Package domain.<feature>, jamais domain.api."
    }
    participant "ApplicationService" {
      path = "application.workflow.<feature>.<Feature>Service"
      kind = "usecase_implementation"
      responsibility = "Implémenter InboundApi et orchestrer validation, SPI et conversion."
    }
    participant "OutboundSpi" {
      path = "domain.spi.<Entity>RepositorySpi"
      kind = "output_port"
      multiplicity = "one_or_more"
      responsibility = "Déclarer les besoins sortants avec le modèle SPI uniquement. Aucun type de domain.model dans la signature."
    }
    participant "SpiModel" {
      path = "domain.spi.<feature>.<Entity>Spi"
      kind = "spi_model"
      responsibility = "Porter l'état échangé par OutboundSpi. Ne pas importer domain.model ni le mapper."
    }
    participant "SpiMapper" {
      path = "domain.mapper.<feature>.<Entity>SpiMapper"
      kind = "boundary_mapper"
      responsibility = "Extensions Kotlin fun <Entity>Spi.toDomain(): <Entity>. Seul fichier autorisé à importer SpiModel et DomainModel ensemble."
    }
    participant "PrimaryAdapter" {
      path = "infra.primary.rest.<Feature>RestController"
      kind = "input_adapter"
      responsibility = "Traduire transport vers InboundApi, sans logique métier."
    }
    participant "SecondaryAdapter" {
      path = "infra.secondary.<technology>.<Entity>RepositorySpiImpl"
      kind = "output_adapter"
      multiplicity = "one_or_more"
      responsibility = "Implémenter OutboundSpi. Convertir l'entité technique vers SpiModel. Ne pas importer domain.model et ne pas appeler toDomain."
    }
    participant "TechnologyRepository" {
      path = "infra.secondary.<technology>.repository.<Entity><Technology>Repository"
      kind = "framework_port"
      responsibility = "Exposer les opérations natives du framework de persistence."
    }
    participant "Validator" {
      path = "domain.validator.<Feature>Validator"
      kind = "domain_policy"
      optional = true
      responsibility = "Valider contexte, ownership, existence et transitions."
    }
    participant "ResponseConverter" {
      path = "domain.converter.<feature>.<Entity>ToResponseConverter"
      kind = "boundary_mapper"
      optional = true
      responsibility = "Produire le DTO de sortie après traitement métier."
    }
  }

  relations {
    relation "PrimaryAdapter" -> "InboundApi" { type = "depends_on" }
    relation "ApplicationService" -> "InboundApi" { type = "implements" }
    relation "ApplicationService" -> "OutboundSpi" { type = "depends_on" }
    relation "ApplicationService" -> "SpiMapper" { type = "depends_on" }
    relation "OutboundSpi" -> "SpiModel" { type = "exposes" }
    relation "SpiMapper" -> "SpiModel" { type = "reads" }
    relation "SpiMapper" -> "DomainModel" { type = "produces" }
    relation "SecondaryAdapter" -> "SpiModel" { type = "returns" }
    relation "ApplicationService" -> "Validator" { type = "depends_on_optional" }
    relation "ApplicationService" -> "ResponseConverter" { type = "depends_on_optional" }
    relation "SecondaryAdapter" -> "OutboundSpi" { type = "implements" }
    relation "SecondaryAdapter" -> "TechnologyRepository" { type = "delegates_to" }
    relation "ApplicationService" -> "DomainModel" { type = "orchestrates" }
  }

  workflow {
    step 1 { actor = "PrimaryAdapter" action = "Recevoir et tracer la requête." }
    step 2 { actor = "PrimaryAdapter" action = "Déléguer à InboundApi." }
    step 3 { actor = "ApplicationService" action = "Lire le contexte d'exécution." }
    step 4 { actor = "ApplicationService" action = "Exécuter Validator si présent." }
    step 5 { actor = "ApplicationService" action = "Charger ou persister via OutboundSpi, puis SpiMapper.toDomain avant toute transition." }
    step 6 { actor = "DomainModel" action = "Exécuter la transition métier sur le modèle domaine, jamais sur SpiModel." }
    step 7 { actor = "ApplicationService" action = "Convertir la réponse si nécessaire." }
  }

  generation {
    required = [
      "InboundApi",
      "ApplicationService",
      "at least one OutboundSpi",
      "PrimaryAdapter",
      "SecondaryAdapter",
      "TechnologyRepository",
      "DomainModel",
      "SpiModel",
      "SpiMapper"
    ]
    optional = ["Validator", "ResponseConverter", "DTO", "Mapper"]
    naming = [
      "<Feature>Api",
      "<Feature>Service",
      "<Entity>RepositorySpi",
      "<Entity>RepositorySpiImpl",
      "<Entity><Technology>Repository",
      "<Feature>RestController",
      "<Entity>Spi",
      "<Entity>SpiMapper"
    ]
    forbidden = [
      "PrimaryAdapter appelle SecondaryAdapter directement",
      "ApplicationService dépend d'un repository technique",
      "Controller contient une transition métier",
      "SecondaryAdapter implémente un cas d'usage entrant",
      "Créer un package application distinct du profil Tontine",
      "Renommer API/SPI/Impl sans demande explicite de la spec",
      "Placer InboundApi sous domain.api",
      "SpiModel ou OutboundSpi importe domain.model",
      "Déclarer toDomain dans le package domain.spi",
      "SecondaryAdapter importe domain.model"
    ]
  }

  tontine_profile {
    execution_binding = "project"
    api_result = "project_result single-or-stream when declared by the project"
    context = "contextual execution when tenant or association is required and supported by the project"
    dependency_injection = "constructor"
    annotations = "framework bindings remain at service and adapter boundaries"
    dto_policy = "InboundApi may expose REST DTOs, matching the existing Tontine codebase."
    persistence_policy = "SpiModel stays free of domain and JPA types. The technical adapter maps to SpiModel. SpiMapper.toDomain produces the domain model."
  }

  tests {
    layout = [
      "test/usecase/<feature>/<Feature>UseCase",
      "test/tester/<Feature>ServiceTester",
      "test/tester/unit/<feature>/<Feature>ServiceUnitTester",
      "test/tester/integration/<feature>/<Feature>ServiceIntegrationTester",
      "test/suite/<feature>/<Feature>UseCaseUT",
      "test/suite/<feature>/<Feature>UseCaseIT",
      "test/infra/secondary/repository/<feature>/InMemory<Entity>RepositorySpiImpl",
      "test/testutil/fluent/<feature>/<Feature>TesterResult",
      "test/testutil/builder/<Dto>TestBuilder"
    ]
    assertion "dependency-direction" {
      verifies = "Primary → API ← Service → SPI ← Secondary."
    }
    assertion "substitution" {
      verifies = "In-memory SPI implementations replace secondary adapters in unit tests."
    }
  }

  composition {
    required_with = ["Populator/Converter"]
    compatible = ["Validator", "FluentCaseTest", "TransactionalOutbox"]
  }
```
