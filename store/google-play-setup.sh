#!/usr/bin/env bash
# Lets this repository's main branch upload to Google Play, without a key that could leak.
# Run it once in Google Cloud Shell. Running it again changes nothing that is already there.
#
# It creates a Google Cloud project with one service account. That account can't do anything until it is
# invited in Play Console, where it should only get this one app and its testing tracks.
set -euo pipefail

repository=1515662463 # 42dotmk/tarn. The number stays the same if the name changes hands.
export CLOUDSDK_CORE_DISABLE_PROMPTS=1

project=$(gcloud projects list --filter='name="TarnView uploads"' --format='value(projectId)' --limit=1)
if [ -z "$project" ]; then
  project="tarnview-uploads-$(od -An -N3 -tx1 /dev/urandom | tr -d ' \n')"
  gcloud projects create "$project" --name="TarnView uploads"
fi
gcloud services enable androidpublisher.googleapis.com iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com --project="$project"

account="github-uploads@$project.iam.gserviceaccount.com"
gcloud iam service-accounts describe "$account" --project="$project" > /dev/null 2>&1 ||
  gcloud iam service-accounts create github-uploads --display-name="GitHub uploads" --project="$project"

pool=(--workload-identity-pool=github --location=global --project="$project")
gcloud iam workload-identity-pools describe github --location=global --project="$project" > /dev/null 2>&1 ||
  gcloud iam workload-identity-pools create github --location=global --display-name=GitHub --project="$project"
gcloud iam workload-identity-pools providers describe tarn "${pool[@]}" > /dev/null 2>&1 ||
  gcloud iam workload-identity-pools providers create-oidc tarn "${pool[@]}" \
    --issuer-uri=https://token.actions.githubusercontent.com \
    --attribute-mapping='google.subject=assertion.sub,attribute.repository_id=assertion.repository_id' \
    --attribute-condition="assertion.repository_id == '$repository' && assertion.ref == 'refs/heads/main' && assertion.event_name in ['push', 'workflow_dispatch']"

number=$(gcloud projects describe "$project" --format='value(projectNumber)')
members="principalSet://iam.googleapis.com/projects/$number/locations/global/workloadIdentityPools/github/attribute.repository_id/$repository"
# A new account can take a moment to be known everywhere.
for attempt in 1 2 3 4 5 6; do
  gcloud iam service-accounts add-iam-policy-binding "$account" --project="$project" \
    --role=roles/iam.workloadIdentityUser --member="$members" > /dev/null && break
  [ "$attempt" -lt 6 ] || exit 1
  sleep 10
done

cat <<END

Done. Send these two lines to Claude. They are not secret.

PROVIDER: projects/$number/locations/global/workloadIdentityPools/github/providers/tarn
ACCOUNT: $account
END
