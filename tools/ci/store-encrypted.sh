#!/usr/bin/env bash
# store-encrypted.sh <file> <branch> <token>: puts <file> on <branch>, encrypted for tools/ci/build-cert.txt and cut into
# parts GitHub takes. The branch holds only the latest one.
#   To read it: cat part.* | openssl cms -decrypt -binary -inform DER -inkey key.pem | zstd -d | tar -x
set -euo pipefail
out=$(mktemp -d)
openssl cms -encrypt -binary -aes256 -stream -outform DER -in "$1" "$(dirname "$0")/build-cert.txt" | split -b 90m - "$out/part."
cd "$out"
ls -la
git init -q -b "$2"
git config user.name github-actions
git config user.email github-actions@users.noreply.github.com
for part in part.*; do git add "$part"; done
git commit -q -m "Encrypted build of ${GITHUB_SHA::7}"
git push -q -f "https://x-access-token:$3@github.com/${GITHUB_REPOSITORY}.git" "$2"
