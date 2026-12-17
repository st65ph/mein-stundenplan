#!/usr/bin/env bash
set -euo pipefail
# Use the run creation date in UTC so a rerun retains the same visible version.
created=$(gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID" --jq .created_at)
day=${created:0:10}
version=${day//-/.}
case "${RELEASE_CHANNEL:?RELEASE_CHANNEL fehlt}" in
  beta)
    # Count beta runs of the day, including failed ones, up to this run ID.
    number=$(gh api --paginate "repos/$GITHUB_REPOSITORY/actions/runs?per_page=100&created=$day" | jq -s --argjson id "$GITHUB_RUN_ID" '[.[].workflow_runs[] | select(.name == "Beta APK" and .id <= $id)] | length')
    if (( number < 1 )); then echo 'Beta-Lauf konnte nicht zur Versionsnummerierung gefunden werden.' >&2; exit 1; fi
    version="$version-Beta.$number"
    ;;
  stable) ;;
  *) echo 'Unbekannter Release-Kanal.' >&2; exit 1 ;;
esac
echo "VERSION_NAME=$version" >> "$GITHUB_ENV"
echo "APP_VERSION=$version" >> "$GITHUB_ENV"
echo "Version: $version (UTC)"
