.DEFAULT_GOAL := build
SHELL := /bin/bash

.PHONY: build test test-build docs comments lint lint-fix format install install-tools publish publish-central publish-local publish-check

install-tools:
	python3 -m pip install --quiet --upgrade git+https://github.com/botforge-pro/commentcensor.git

comments:
	commentcensor .

test:
	./gradlew test

test-build:
	./gradlew compileTestKotlin

docs:
	./gradlew dokkaGeneratePublicationHtml

lint: comments
	./gradlew ktlintCheck
	mkdir -p build
	set -o pipefail; ./gradlew detektMain --rerun detektTest --rerun 2>&1 | tee build/detekt.log
	! grep "compiler errors found during analysis" build/detekt.log

lint-fix:
	./gradlew ktlintFormat

format: lint-fix

install:
	$(MAKE) install-tools
	./gradlew --version

build: lint test-build test docs
	./gradlew assemble

publish:
	@test -n "$(CI)" || { echo "publish runs in the release workflow, not locally" >&2; exit 1; }
	./gradlew publishAllPublicationsToGitHubPackagesRepository

publish-central:
	@test -n "$(CI)" || { echo "publish-central runs in the Maven Central workflow, not locally" >&2; exit 1; }
	./gradlew publishAndReleaseToMavenCentral

publish-local:
	./gradlew publishToMavenLocal

publish-check:
	./gradlew publishAllPublicationsToBuildRepository
