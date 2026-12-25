#!/usr/bin/env bash
# Uploads the snapshots of a folder to a GitHub release. It needs gh, with GH_TOKEN and GH_REPO.
set -euo pipefail

directory=$1
# The number is SNAPSHOT_FORMAT, in :core:feeds. The app has the same address in SNAPSHOTS_URL.
release=snapshots-v1

shopt -s nullglob
manifests=("$directory"/*.json)
if [ ${#manifests[@]} -eq 0 ]; then
  echo "There is nothing to publish" >&2
  exit 1
fi

if ! gh release view "$release" > /dev/null 2>&1; then
  gh release create "$release" --latest=false --title "Timetable snapshots" --notes \
    "Timetables for the app, updated every day by a program. They are processed copies of the open data of \
Renfe (Origen de los datos: Renfe Operadora), EMT (Powered by EMT de Madrid, https://www.emtmadrid.es) and \
CRTM (Powered by CRTM, https://www.crtm.es), which do not endorse them. Each .json file has the source, the \
date and the licence of its snapshot."
fi

assets=$(gh release view "$release" --json assets --jq '.assets[].name')
for manifest in "${manifests[@]}"; do
  mode=$(basename "$manifest" .json)
  snapshots=("$directory/$mode"-*.db.gz)
  snapshot=$(basename "${snapshots[0]}")
  # First the snapshot and then the manifest, so that the manifest never names a missing file.
  if ! grep -qxF -- "$snapshot" <<< "$assets"; then
    gh release upload "$release" "$directory/$snapshot"
  fi
  gh release upload "$release" "$manifest" --clobber
  while read -r old; do
    if [[ $old == "$mode"-*.db.gz && $old != "$snapshot" ]]; then
      gh release delete-asset "$release" "$old" --yes
    fi
  done <<< "$assets"
done
