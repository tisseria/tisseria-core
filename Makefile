# Démarrage local des services.
# Chaque cible charge env/common.env puis env/<service>.env si le fichier existe.
# Le dossier env/ est local et ignoré par git. Créer les fichiers au fur et à mesure.
# make          aide
# make iam      IAM :8081
# make gateway  passerelle :8888
# make all      iam, gateway, catalog et job en parallèle

ROOT := $(patsubst %/,%,$(dir $(abspath $(lastword $(MAKEFILE_LIST)))))

.DEFAULT_GOAL := help

.PHONY: help all iam gateway catalog job escalia docs docs-serve backoffice backoffice-serve

help:
	@printf '%s\n' \
	  'make iam         IAM            http://localhost:8081   env/iam.env' \
	  'make gateway     Passerelle     http://localhost:8888   env/gateway.env' \
	  'make catalog     Catalogue      http://localhost:8080   env/catalog.env' \
	  'make job         Job            http://localhost:8082   env/job.env' \
	  'make escalia     Escalia test   http://localhost:8092   env/escalia.env     (dossier local)' \
	  'make docs        Documentation  http://localhost:3000   env/docs.env        (dev)' \
	  'make docs-serve  Documentation  http://localhost:3000   build puis start' \
	  'make backoffice  Backoffice     http://localhost:3201   env/backoffice.env  (dev)' \
	  'make backoffice-serve  Backoffice http://localhost:3201  build puis start' \
	  'make all         iam, gateway, catalog et job en parallèle' \
	  'env/common.env, s'\''il existe, est chargé avant le fichier du service.'

all:
	@$(MAKE) --no-print-directory -j4 iam gateway catalog job

iam:
	@$(call run-spring,tisseria-iam-service,iam,http://localhost:8081)

gateway:
	@$(call run-spring,tisseria-api-gateway,gateway,http://localhost:8888)

catalog:
	@$(call run-spring,tisseria-security-catalog,catalog,http://localhost:8080)

job:
	@$(call run-spring,tisseria-job,job,http://localhost:8082)

escalia:
	@test -d $(ROOT)/escalia-test
	@$(call run-spring,escalia-test,escalia,http://localhost:8092)

docs:
	@$(call run-node,tisseria-docs,docs,http://localhost:3000,dev)

docs-serve:
	@$(call run-node,tisseria-docs,docs,http://localhost:3000,serve)

backoffice:
	@$(call run-node,tisseria-backoffice,backoffice,http://localhost:3201,dev)

backoffice-serve:
	@$(call run-node,tisseria-backoffice,backoffice,http://localhost:3201,serve)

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
