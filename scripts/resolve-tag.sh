#!/usr/bin/env bash
# Splits a release tag of a shared library into the Gradle project and the version.
#
#   scripts/resolve-tag.sh identity-v1.2.3     ->  library=javanix-common-identity
#                                                  version=1.2.3
#
# The tag is <name>-vX.Y.Z with <name> one of identity, web, testkit (the release product is lib-<name>); the Gradle project
# and the Maven artifact are javanix-common-<name>. Used by the publish workflow (it appends the two lines to $GITHUB_OUTPUT)
# and by hand. Exits 1 on any other shape, so a stray tag publishes nothing.
set -euo pipefail

tag=${1:?usage: resolve-tag.sh <tag>}
if [[ "$tag" =~ ^(identity|web|testkit)-v([0-9]+\.[0-9]+\.[0-9]+)$ ]]; then
  echo "library=javanix-common-${BASH_REMATCH[1]}"
  echo "version=${BASH_REMATCH[2]}"
else
  echo "error: '$tag' is not (identity|web|testkit)-vX.Y.Z" >&2
  exit 1
fi
