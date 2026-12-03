#!/usr/bin/env bash
set -euo pipefail

echo '::error title=PipelineFailure::At least one required job failed. Review the failing job before promotion.'
printf '## PipelineFailure\n\nReview failed jobs and stop promotion. Run: %s/%s/actions/runs/%s\n' \
  "$GITHUB_SERVER_URL" "$GITHUB_REPOSITORY" "$GITHUB_RUN_ID" >> "$GITHUB_STEP_SUMMARY"
