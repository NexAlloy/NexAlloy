#!/usr/bin/env bash
set -eu

query=device_name=px_9a
if [[ ${1:-} == --old-store ]]; then
  shift
  case ${1:-} in
    com.google.android.youtube|com.google.android.apps.youtube.music) query="old_store=1&$query" ;;
    *) echo "--old-store is only verified for YouTube and YouTube Music" >&2; exit 2 ;;
  esac
fi

if [[ $# != 3 || ! $2 =~ ^(latest|0|[1-9][0-9]*)$ ]]; then
  echo "Usage: $0 [--old-store] PACKAGE VERSION_CODE|latest|0 OUTPUT_APK" >&2
  exit 2
fi

curl --fail --location --silent --show-error --output "$3" \
  "https://play.chsbuffer.work/download/$1/$2/base.apk?$query"
