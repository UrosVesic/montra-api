#!/usr/bin/env bash
# Builds the native binary (Docker), uploads function.zip to the artifacts bucket and points
# the `live` alias (used by API Gateway) at the new version.
#
# Usage: ./deploy.sh               (build + deploy)
#        SKIP_BUILD=1 ./deploy.sh  (deploy the existing target/function.zip)
set -euo pipefail
cd "$(dirname "$0")"

FUNCTION=montra-api
ALIAS=live
BUCKET=${ARTIFACTS_BUCKET:-montra-artifacts-288761758415}
KEY=api/$(date +%Y%m%d-%H%M%S).zip
ZIP=target/function.zip

if [[ -z "${SKIP_BUILD:-}" ]]; then
  echo "==> Building native image"
  ./build-native.sh
fi
[[ -f "$ZIP" ]] || { echo "Zip not found: $ZIP" >&2; exit 1; }

echo "==> Uploading s3://$BUCKET/$KEY"
aws s3 cp "$ZIP" "s3://$BUCKET/$KEY" --only-show-errors

echo "==> Publishing new version"
VERSION=$(aws lambda update-function-code \
  --function-name "$FUNCTION" \
  --s3-bucket "$BUCKET" --s3-key "$KEY" \
  --publish --query Version --output text)

if ! aws lambda wait published-version-active --function-name "$FUNCTION" --qualifier "$VERSION"; then
  echo "v$VERSION did not become active; $ALIAS unchanged." >&2
  exit 1
fi

aws lambda update-alias --function-name "$FUNCTION" --name "$ALIAS" \
  --function-version "$VERSION" --output text --query FunctionVersion >/dev/null
echo "==> $ALIAS -> v$VERSION"
