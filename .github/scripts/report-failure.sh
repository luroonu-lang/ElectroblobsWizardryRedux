#!/usr/bin/env bash
# Publishes the important part of a failed Gradle log as a check run on the commit, so the errors can be read on the
# commit's checks page or through the GitHub API without downloading the whole log.
#
# Usage: report-failure.sh <log file> <check run name>
# Needs GH_TOKEN (with checks: write), GITHUB_REPOSITORY and REPORT_SHA (or GITHUB_SHA).
set -u

log="$1"
name="$2"
sha="${REPORT_SHA:-$GITHUB_SHA}"
report="$(mktemp)"
trimmed="$(mktemp)"

if [ ! -f "$log" ]; then
  echo "The step failed before writing $log" > "$log"
fi

{
  echo "## Compile errors"
  echo '```text'
  grep -E -A4 '\.java:[0-9]+: error:' "$log" | head -n 600
  echo '```'
  echo
  echo "## What went wrong"
  echo '```text'
  awk '/^\* What went wrong:/ { p = 1 } p { print } /^\* Try:/ { p = 0 }' "$log" | head -n 200
  echo '```'
  echo
  echo "## Errors, exceptions and failed tests"
  echo '```text'
  grep -E -i 'error|exception|caused by|failed|crash|at com\.binaris' "$log" | head -n 400
  echo '```'
  echo
  echo "## End of the log"
  echo '```text'
  tail -n 150 "$log"
  echo '```'
} > "$report"

# The text of a check run is capped at 65535 characters
head -c 64000 "$report" > "$trimmed"

jq -n --arg name "$name" --arg sha "$sha" --rawfile text "$trimmed" '{
  name: $name,
  head_sha: $sha,
  status: "completed",
  conclusion: "failure",
  output: { title: $name, summary: "The important part of the Gradle log", text: $text }
}' > "$report.json"

if gh api "repos/$GITHUB_REPOSITORY/check-runs" --input "$report.json" > /dev/null; then
  echo "Published the check run \"$name\""
else
  echo "Couldn't publish the check run \"$name\"" >&2
  exit 1
fi
