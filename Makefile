# Démarrage local des services.
# Chaque cible charge env/common.env puis env/<service>.env si le fichier existe.
# Le dossier env/ est local et ignoré par git. Créer les fichiers au fur et à mesure.
# make          aide
# make iam      IAM :8081
# make gateway  passerelle :8888
# make gtw      alias de gateway
# make all      iam, gateway, catalog et job en parallèle
# make kill gtw arrête la passerelle
# make kill all arrête tous les services connus
# make e2e         Karate, tous les profils
# make e2e iam     Karate, scénarios tagués @iam
# make e2e catalog Karate, scénarios tagués @catalog

ROOT := $(patsubst %/,%,$(dir $(abspath $(lastword $(MAKEFILE_LIST)))))
KILLING := $(filter kill,$(MAKECMDGOALS))
E2EING := $(filter e2e,$(MAKECMDGOALS))
# Le mot qui suit `make e2e` est le tag Karate du service. `gtw` vaut `gateway`.
E2E_PROFILE_NAMES := iam gateway catalog job escalia
E2E_RAW := $(filter $(E2E_PROFILE_NAMES),$(MAKECMDGOALS))
ifneq ($(filter gtw,$(MAKECMDGOALS)),)
E2E_RAW += gateway
endif
comma := ,
empty :=
space := $(empty) $(empty)
E2E_PROFILE := $(subst $(space),$(comma),$(sort $(E2E_RAW)))
E2E_REPORT := $(ROOT)/tisseria-e2e/target/karate-reports/e2e-report.html

.DEFAULT_GOAL := help

.PHONY: help kill all iam gateway gtw catalog catalog-lib job escalia docs docs-serve backoffice backoffice-serve frontend backend e2e e2e-up e2e-down

help:
	@printf '%s\n' \
	  'make iam         IAM            http://localhost:8081   env/iam.env' \
	  'make gateway     Passerelle     http://localhost:8888   env/gateway.env' \
	  'make gtw         alias de gateway' \
	  'make catalog     Catalogue      http://localhost:8080   env/catalog.env' \
	  'make catalog-lib Permissions   installe com.tisseria:tisseria-security-catalog-permissions:0.1.0-SNAPSHOT' \
	  'make job         Job            http://localhost:8082   env/job.env' \
	  'make escalia     Escalia test   http://localhost:8092   env/escalia.env     (dossier local)' \
	  'make docs        Documentation  http://localhost:3000   env/docs.env        (dev)' \
	  'make docs-serve  Documentation  http://localhost:3000   build puis start' \
	  'make backoffice  Backoffice     http://localhost:3201   env/backoffice.env  (dev)' \
	  'make backoffice-serve  Backoffice http://localhost:3201  build puis start' \
	  'make all         iam, gateway, catalog et job en parallèle' \
	  'make kill gtw    arrête la passerelle (gtw = gateway)' \
	  'make kill iam gtw  arrête une sélection' \
	  'make kill frontend  docs + backoffice' \
	  'make kill backend   iam, gateway, catalog, job, escalia' \
	  'make kill all    arrête iam, gateway, catalog, job, escalia, docs, backoffice' \
	  'make e2e         Karate, tous les profils, puis rapport HTML' \
	  'make e2e iam     Karate, profil @iam' \
	  'make e2e catalog Karate, profil @catalog' \
	  'make e2e-up      Floci http://localhost:4566 et Mailpit http://localhost:8025 (local)' \
	  'make e2e-down    arrête Floci et Mailpit' \
	  'E2E_PASSWORD est lu dans l'\''environnement, jamais écrit dans le dépôt.' \
	  'Contre dev ou nprod : poser E2E_BASE_URL, ne pas lancer e2e-up.' \
	  'env/common.env, s'\''il existe, est chargé avant le fichier du service.'

ifeq ($(KILLING),)

all:
	@$(MAKE) --no-print-directory -j4 iam gateway catalog job

iam:
ifeq ($(E2EING),)
	@$(call run-spring,tisseria-iam-service,iam,http://localhost:8081)
else
	@:
endif

gateway gtw:
ifeq ($(E2EING),)
	@$(call run-spring,tisseria-api-gateway,gateway,http://localhost:8888)
else
	@:
endif

ifeq ($(E2EING),)
catalog: catalog-lib
	@$(call run-spring,tisseria-security-catalog,catalog,http://localhost:8080)
else
catalog:
	@:
endif

job:
ifeq ($(E2EING),)
	@$(call run-spring,tisseria-job,job,http://localhost:8082)
else
	@:
endif

escalia:
ifeq ($(E2EING),)
	@test -d $(ROOT)/escalia-test
	@$(call run-spring,escalia-test,escalia,http://localhost:8092)
else
	@:
endif

docs:
	@$(call run-node,tisseria-docs,docs,http://localhost:3000,dev)

docs-serve:
	@$(call run-node,tisseria-docs,docs,http://localhost:3000,serve)

backoffice:
	@$(call run-node,tisseria-backoffice,backoffice,http://localhost:3201,dev)

backoffice-serve:
	@$(call run-node,tisseria-backoffice,backoffice,http://localhost:3201,serve)

e2e-up:
	docker compose -f $(ROOT)/tisseria-e2e/docker-compose.yml up -d

e2e-down:
	docker compose -f $(ROOT)/tisseria-e2e/docker-compose.yml down

e2e:
	@cd $(ROOT); \
	mvn -pl tisseria-e2e verify -De2e.skip=false $(if $(E2E_PROFILE),-De2e.profile='$(E2E_PROFILE)',); \
	status=$$?; \
	if [ -n '$(E2E_PROFILE)' ]; then printf '%s\n' 'profil    $(E2E_PROFILE)'; else printf '%s\n' 'profil    tous'; fi; \
	if [ -f '$(E2E_REPORT)' ]; then printf '%s\n' 'rapport   $(E2E_REPORT)'; else printf '%s\n' 'rapport   absent'; fi; \
	exit $$status

else

# `make kill all` ne doit pas relancer les services.
all iam gateway gtw catalog job escalia docs docs-serve backoffice backoffice-serve frontend backend:
	@:

endif

catalog-lib:
	cd $(ROOT) && mvn -pl tisseria-security-catalog-permissions -am install

kill:
	@$(call kill-services,$(filter-out kill,$(MAKECMDGOALS)))

# Une seule ligne de recette : macOS GNU Make 3.81 n'a pas .ONESHELL.
define run-spring
set -e; \
cd $(ROOT)/$(1); \
set -a; \
if [ -f $(ROOT)/env/common.env ]; then . $(ROOT)/env/common.env; fi; \
if [ -f $(ROOT)/env/$(2).env ]; then . $(ROOT)/env/$(2).env; fi; \
set +a; \
printf '%s  %s\n' '$(2)' '$(3)'; \
exec mvn spring-boot:run -Dspring-boot.run.profiles=local
endef

define run-node
set -e; \
cd $(ROOT)/$(1); \
set -a; \
if [ -f $(ROOT)/env/common.env ]; then . $(ROOT)/env/common.env; fi; \
if [ -f $(ROOT)/env/$(2).env ]; then . $(ROOT)/env/$(2).env; fi; \
set +a; \
printf '%s  %s\n' '$(2)' '$(3)'; \
exec npm run $(4)
endef

define kill-services
export PATH="/usr/local/bin:/opt/homebrew/bin:$$PATH"; \
names='$(strip $(1))'; \
if [ -z "$$names" ]; then \
  printf '%s\n' \
    'make kill <service…>' \
    '  iam                 :8081' \
    '  gtw | gateway       :8888' \
    '  catalog             :8080' \
    '  job                 :8082' \
    '  escalia             :8092' \
    '  docs | docs-serve   :3000' \
    '  backoffice | backoffice-serve  :3201' \
    '  frontend            docs + backoffice' \
    '  backend             iam gateway catalog job escalia' \
    '  all' \
    'Après chaque stop : kill-pid <port> (ex. kill-pid 8081).' ; \
  exit 0; \
fi; \
stop() { \
  _name=$$1; _port=$$2; _pat=$$3; \
  _pids=`lsof -nP -iTCP:$$_port -sTCP:LISTEN -t 2>/dev/null`; \
  if [ -n "$$_pids" ]; then \
    kill $$_pids 2>/dev/null || true; \
    sleep 0.2; \
    printf 'stopped  %s  :%s\n' "$$_name" "$$_port"; \
  else \
    printf 'already stopped  %s  :%s\n' "$$_name" "$$_port"; \
  fi; \
  if [ -n "$$_pat" ]; then pkill -f "$$_pat" 2>/dev/null || true; fi; \
  printf 'kill-pid %s\n' "$$_port"; \
  if command -v kill-pid >/dev/null 2>&1; then \
    printf 'y\n' | kill-pid "$$_port"; \
  else \
    _left=`lsof -ti :$$_port 2>/dev/null`; \
    if [ -n "$$_left" ]; then kill -9 $$_left 2>/dev/null || true; fi; \
  fi; \
}; \
expanded=''; \
for name in $$names; do \
  case $$name in \
    all) expanded="$$expanded iam gateway catalog job escalia docs backoffice" ;; \
    frontend) expanded="$$expanded docs backoffice" ;; \
    backend) expanded="$$expanded iam gateway catalog job escalia" ;; \
    gtw|gateway) expanded="$$expanded gateway" ;; \
    docs-serve) expanded="$$expanded docs" ;; \
    backoffice-serve) expanded="$$expanded backoffice" ;; \
    iam|catalog|job|escalia|docs|backoffice) expanded="$$expanded $$name" ;; \
    *) printf 'inconnu: %s\n' "$$name" >&2; exit 1 ;; \
  esac; \
done; \
seen=' '; \
for name in $$expanded; do \
  case $$seen in *" $$name "*) continue ;; esac; \
  seen="$$seen$$name "; \
  case $$name in \
    iam) stop iam 8081 'tisseria-iam-service.*spring-boot:run' ;; \
    gateway) stop gateway 8888 'tisseria-api-gateway.*spring-boot:run' ;; \
    catalog) stop catalog 8080 'tisseria-security-catalog[^-].*spring-boot:run' ;; \
    job) stop job 8082 'tisseria-job.*spring-boot:run' ;; \
    escalia) stop escalia 8092 'escalia-test.*spring-boot:run' ;; \
    docs) stop docs 3000 'tisseria-docs' ;; \
    backoffice) stop backoffice 3201 'tisseria-backoffice' ;; \
  esac; \
done
endef
