#!/usr/bin/env bash
# Create the signing key of the release package and put it where the build
# can reach it.
#
# The release build signs the package with a key the build keeps in its
# secrets.  This script makes that key and prints the commands that hand it
# over.  The key is the app's identity from now on: a build signed with it
# can be installed over an existing one, and a build signed with a different
# key cannot.  Keep a copy of the file somewhere safe, and never commit it.
#
#   bash scripts/make_release_keystore.sh [keystore.jks]
#
set -euo pipefail

KEYSTORE="${1:-gsroot-release.jks}"
ALIAS="${GSROOT_KEY_ALIAS:-gsroot}"
VALIDITY="${GSROOT_KEY_VALIDITY:-10000}"
PASSWORD="${GSROOT_KEY_PASSWORD:-}"

if [ -e "$KEYSTORE" ]; then
  echo "! $KEYSTORE already exists; move it away first."
  exit 1
fi

if ! command -v keytool >/dev/null 2>&1; then
  echo "! keytool is not on the path; a JDK is needed."
  exit 1
fi

if [ -z "$PASSWORD" ]; then
  read -r -s -p "password for the key: " PASSWORD
  echo
  read -r -s -p "password again: " AGAIN
  echo
  if [ "$PASSWORD" != "$AGAIN" ]; then
    echo "! the two passwords are not the same."
    exit 1
  fi
fi

keytool -genkeypair \
  -keystore "$KEYSTORE" \
  -alias "$ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity "$VALIDITY" \
  -storepass "$PASSWORD" \
  -keypass "$PASSWORD" \
  -dname "CN=GsRoot, OU=GsRoot, O=GsRoot, L=, ST=, C=CN"

chmod 600 "$KEYSTORE"

echo
echo "The key is in $KEYSTORE.  Give it to the build with:"
echo
echo "  gh secret set GSROOT_KEYSTORE_B64 --body \"\$(base64 -w0 '$KEYSTORE')\""
echo "  gh secret set GSROOT_KEYSTORE_PASSWORD --body '$PASSWORD'"
echo "  gh secret set GSROOT_KEY_ALIAS --body '$ALIAS'"
echo "  gh secret set GSROOT_KEY_PASSWORD --body '$PASSWORD'"
echo
echo "Without the GH_TOKEN and the 'repo' scope the command needs:"
echo
echo "  https://github.com/GSvegetable/GsRoot/settings/secrets/actions"
echo
echo "Keep $KEYSTORE.  Without it no release can replace the one that is out."
