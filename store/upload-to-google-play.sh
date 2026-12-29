#!/usr/bin/env bash
# Puts an app bundle on Google Play's internal testing track, and on no other.
# Usage: TOKEN=<access token> VERSION=<name> upload-to-google-play.sh <bundle.aab>
#    or: TOKEN=<access token> upload-to-google-play.sh --check, which changes nothing
set -euo pipefail

bundle=$1
app=com.codechem.tarnview
host=${GOOGLE_PLAY_HOST:-https://androidpublisher.googleapis.com}
api="$host/androidpublisher/v3/applications/$app"
reply=$(mktemp)

# Prints Google's answer. Shows its error and fails if it refuses.
call() {
  local method=$1 url=$2 status
  shift 2
  status=$(curl -sS --max-time 600 -o "$reply" -w '%{http_code}' -X "$method" -H "Authorization: Bearer $TOKEN" "$@" "$url")
  if [[ $status != 2* ]]; then
    echo "Google Play answered $status: $(jq -r '.error.message // .' "$reply" 2> /dev/null || cat "$reply")" >&2
    return 1
  fi
  cat "$reply"
}

release() {
  local body
  body=$(jq -n --arg name "$VERSION" --arg code "$code" --arg status "$1" \
    '{track: "internal", releases: [{name: $name, versionCodes: [$code], status: $status}]}')
  call PUT "$api/edits/$edit/tracks/internal" -H 'Content-Type: application/json' -d "$body" > /dev/null &&
    call POST "$api/edits/$edit:commit" -d '' > /dev/null
}

edit=$(call POST "$api/edits" -H 'Content-Type: application/json' -d '{}' | jq -er .id)
if [ "$bundle" = --check ]; then
  call GET "$api/edits/$edit/tracks/internal" | jq -c '.releases // []'
  call DELETE "$api/edits/$edit" > /dev/null
  echo "::notice::Google Play lets this account in."
  exit
fi
code=$(call POST "$host/upload/androidpublisher/v3/applications/$app/edits/$edit/bundles?uploadType=media" \
  -H 'Content-Type: application/octet-stream' --data-binary "@$bundle" | jq -er .versionCode)

if release completed; then
  echo "::notice::Version $VERSION ($code) is out to the internal testers."
elif grep -qi 'draft app' "$reply"; then
  # Google allows only drafts until the app has been reviewed once.
  release draft
  echo "::warning::Version $VERSION ($code) is waiting as a draft. Roll it out in Play Console, under Internal testing."
else
  exit 1
fi
