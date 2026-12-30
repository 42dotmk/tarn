#!/usr/bin/env bash
# Everything GitHub does on Google Play. It can only reach the internal testing track, never the public store.
# Each command needs TOKEN=<access token>.
#
#   google-play.sh upload <bundle.aab>   puts a version (VERSION=<name>) on internal testing
#   google-play.sh listing               fills in the texts, pictures and contact details from this folder
#   google-play.sh check                 shows the releases and signing keys, and changes nothing
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
app=com.codechem.tarnview
host=${GOOGLE_PLAY_HOST:-https://androidpublisher.googleapis.com}
path="androidpublisher/v3/applications/$app"
api="$host/$path"
uploads="$host/upload/$path"
json='Content-Type: application/json'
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
  call PUT "$api/edits/$edit/tracks/internal" -H "$json" -d "$body" > /dev/null &&
    # Without this, Google cancels a review that is running and starts it over.
    call POST "$api/edits/$edit:commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW" -d '' > /dev/null
}

upload() {
  code=$(call POST "$uploads/edits/$edit/bundles?uploadType=media" \
    -H 'Content-Type: application/octet-stream' --data-binary "@$1" | jq -er .versionCode)
  if release completed; then
    echo "::notice::Version $VERSION ($code) is out to the internal testers."
  elif grep -qi 'draft app' "$reply"; then
    # Google allows only drafts until the app has been reviewed once.
    release draft
    echo "::warning::Version $VERSION ($code) is waiting as a draft. Roll it out in Play Console, under Internal testing."
  else
    if grep -qi 'review' "$reply"; then
      echo "::error::Google is reviewing the app, so $VERSION ($code) was not uploaded. Re-run this job once the review is over."
    fi
    exit 1
  fi
}

picture() {
  call POST "$uploads/edits/$edit/listings/$language/$1?uploadType=media" -H 'Content-Type: image/png' --data-binary "@$2" > /dev/null
}

listing() {
  local public body kind shot
  # Once people can find the app, a new listing would go public after Google's review. That stays a decision for a person.
  public=$(call GET "$api/edits/$edit/tracks" |
    jq -r '[.tracks[]? | select(.track != "internal") | select(any(.releases[]?; .status != "draft")) | .track] | join(", ")')
  if [ -n "$public" ]; then
    echo "::error::The app is already released on: $public. Change the listing in Play Console instead."
    exit 1
  fi

  language=$(call GET "$api/edits/$edit/details" | jq -er .defaultLanguage)
  call PATCH "$api/edits/$edit/details" -H "$json" \
    -d '{"contactEmail": "contact@codechem.com", "contactWebsite": "https://codechem.com"}' > /dev/null
  body=$(jq -n --arg language "$language" --rawfile title "$here/listing/title.txt" --rawfile short "$here/listing/short.txt" \
    --rawfile full "$here/listing/full.txt" '{$language, title: ($title | rtrimstr("\n")),
      shortDescription: ($short | rtrimstr("\n")), fullDescription: ($full | rtrimstr("\n"))}')
  call PUT "$api/edits/$edit/listings/$language" -H "$json" -d "$body" > /dev/null

  for kind in icon featureGraphic phoneScreenshots; do
    call DELETE "$api/edits/$edit/listings/$language/$kind" > /dev/null
  done
  picture icon "$here/graphics/icon.png"
  picture featureGraphic "$here/graphics/feature.png"
  for shot in "$here"/graphics/[0-9]*.png; do picture phoneScreenshots "$shot"; done

  # Hold the changes back from Google's review where Google allows that. Otherwise it reviews them on its own.
  local commit="$api/edits/$edit:commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW"
  if ! call POST "$commit&changesNotSentForReview=true" -d '' > /dev/null; then
    grep -q changesNotSentForReview "$reply" || exit 1
    call POST "$commit" -d '' > /dev/null
  fi
  echo "::notice::The $language listing is filled in. It isn't public."
}

check() {
  local releases code
  releases=$(call GET "$api/edits/$edit/tracks/internal" | jq -c '.releases // []')
  echo "Internal testing: $releases"
  for code in $(jq -r '.[].versionCodes[]?' <<< "$releases"); do
    echo "Keys Google signs $code with: $(call GET "$api/generatedApks/$code" | jq -c '[.generatedApks[]?.certificateSha256Hash]')"
  done
  call DELETE "$api/edits/$edit" > /dev/null
  echo "::notice::Google Play lets this account in."
}

case ${1:-} in upload | listing | check) ;; *) echo "See the top of this file." >&2; exit 2 ;; esac
edit=$(call POST "$api/edits" -H "$json" -d '{}' | jq -er .id)
"$@"
